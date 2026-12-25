// Command darts-server is a tiny sync API that keeps a permanent shared
// record of all players and finished darts legs.
package main

import (
	"context"
	"crypto/rand"
	"database/sql"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"log"
	"net/http"
	"os"
	"os/signal"
	"path/filepath"
	"strconv"
	"strings"
	"syscall"
	"time"

	_ "modernc.org/sqlite"
)

const (
	maxBodyBytes       = 20 << 20
	maxGamesPerRequest = 2000
	maxPlayersPerGame  = 32
	maxHitEntries      = 200
	gamesReturned      = 5000
)

type playerStat struct {
	PlayerID      string         `json:"pid"`
	Name          string         `json:"name"`
	Place         int            `json:"place"`
	Darts         int            `json:"darts"`
	Points        int            `json:"pts"`
	Turns         int            `json:"turns"`
	Busts         int            `json:"busts"`
	Finishes      int            `json:"fin"`
	BestTurn      int            `json:"bt"`
	BestCheckout  int            `json:"bc"`
	DoublesThrown int            `json:"dt"`
	DoublesHit    int            `json:"dh"`
	Bulls         int            `json:"bulls"`
	Hits          map[string]int `json:"hits"`
}

type gameRecord struct {
	ID         int64        `json:"id"`
	FinishedAt int64        `json:"ts"`
	StartScore int          `json:"start"`
	DoubleOut  bool         `json:"dout"`
	Players    []playerStat `json:"players"`
}

type server struct {
	db *sql.DB
}

func main() {
	dataDir := env("DATA_DIR", "/var/lib/darts")
	addr := env("ADDR", "127.0.0.1:8097")

	if err := os.MkdirAll(dataDir, 0o750); err != nil {
		log.Fatalf("data dir: %v", err)
	}
	// The db lives on NFS (see reposado/darts.nix), where WAL is unsafe: WAL
	// needs a shared-memory index that does not work across NFS clients. A
	// rollback journal with FULL sync is slower but correct for the single
	// writer this service is.
	dsn := "file:" + filepath.Join(dataDir, "darts.db") +
		"?_pragma=busy_timeout(5000)&_pragma=journal_mode(DELETE)&_pragma=synchronous(FULL)"
	db, err := sql.Open("sqlite", dsn)
	if err != nil {
		log.Fatalf("open db: %v", err)
	}
	defer db.Close()
	db.SetMaxOpenConns(1)

	if err := migrate(db); err != nil {
		log.Fatalf("migrate: %v", err)
	}

	s := &server{db: db}
	mux := http.NewServeMux()
	mux.HandleFunc("GET /api/health", s.health)
	mux.HandleFunc("POST /api/sync", s.sync)

	httpServer := &http.Server{
		Addr:              addr,
		Handler:           withLogging(mux),
		ReadHeaderTimeout: 10 * time.Second,
		ReadTimeout:       30 * time.Second,
		WriteTimeout:      60 * time.Second,
	}

	go func() {
		log.Printf("darts-server listening on %s (db %s)", addr, dsn)
		if err := httpServer.ListenAndServe(); err != nil && !errors.Is(err, http.ErrServerClosed) {
			log.Fatalf("listen: %v", err)
		}
	}()

	stop := make(chan os.Signal, 1)
	signal.Notify(stop, syscall.SIGINT, syscall.SIGTERM)
	<-stop
	ctx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	_ = httpServer.Shutdown(ctx)
}

func migrate(db *sql.DB) error {
	_, err := db.Exec(`
		CREATE TABLE IF NOT EXISTS players (
			id TEXT PRIMARY KEY,
			name TEXT NOT NULL,
			name_key TEXT NOT NULL UNIQUE
		);
		CREATE TABLE IF NOT EXISTS games (
			id INTEGER PRIMARY KEY,
			finished_at INTEGER NOT NULL,
			payload TEXT NOT NULL
		);
		CREATE INDEX IF NOT EXISTS games_finished_at ON games(finished_at);
	`)
	return err
}

func (s *server) health(w http.ResponseWriter, r *http.Request) {
	var games, players int
	_ = s.db.QueryRow(`SELECT COUNT(*) FROM games`).Scan(&games)
	_ = s.db.QueryRow(`SELECT COUNT(*) FROM players`).Scan(&players)
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "games": games, "players": players})
}

func (s *server) sync(w http.ResponseWriter, r *http.Request) {
	body, err := io.ReadAll(http.MaxBytesReader(w, r.Body, maxBodyBytes))
	if err != nil {
		httpError(w, http.StatusRequestEntityTooLarge, "body too large")
		return
	}

	var request struct {
		Games []gameRecord `json:"games"`
	}
	if err := json.Unmarshal(body, &request); err != nil {
		httpError(w, http.StatusBadRequest, "invalid json: "+err.Error())
		return
	}
	if len(request.Games) > maxGamesPerRequest {
		httpError(w, http.StatusBadRequest, "too many games in one request")
		return
	}

	tx, err := s.db.Begin()
	if err != nil {
		httpError(w, http.StatusInternalServerError, "db busy")
		return
	}
	defer tx.Rollback()

	for i := range request.Games {
		game := &request.Games[i]
		if err := normalizeGame(game); err != nil {
			httpError(w, http.StatusBadRequest, fmt.Sprintf("game %d: %v", game.ID, err))
			return
		}
		for p := range game.Players {
			id, name, err := canonicalPlayer(tx, game.Players[p].Name)
			if err != nil {
				httpError(w, http.StatusInternalServerError, "player lookup failed")
				return
			}
			game.Players[p].PlayerID = id
			game.Players[p].Name = name
		}
		payload, err := json.Marshal(game)
		if err != nil {
			httpError(w, http.StatusInternalServerError, "encode failed")
			return
		}
		if _, err := tx.Exec(
			`INSERT INTO games(id, finished_at, payload) VALUES(?, ?, ?) ON CONFLICT(id) DO NOTHING`,
			game.ID, game.FinishedAt, string(payload),
		); err != nil {
			httpError(w, http.StatusInternalServerError, "store failed")
			return
		}
	}
	if err := tx.Commit(); err != nil {
		httpError(w, http.StatusInternalServerError, "commit failed")
		return
	}

	games, err := s.loadGames(gamesReturned)
	if err != nil {
		httpError(w, http.StatusInternalServerError, "load failed")
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{"games": games})
}

func (s *server) loadGames(limit int) ([]json.RawMessage, error) {
	rows, err := s.db.Query(
		`SELECT payload FROM games ORDER BY finished_at DESC, id DESC LIMIT ?`, limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	games := make([]json.RawMessage, 0, 128)
	for rows.Next() {
		var payload string
		if err := rows.Scan(&payload); err != nil {
			return nil, err
		}
		games = append(games, json.RawMessage(payload))
	}
	return games, rows.Err()
}

func canonicalPlayer(tx *sql.Tx, name string) (string, string, error) {
	key := strings.ToLower(name)
	var id, stored string
	err := tx.QueryRow(`SELECT id, name FROM players WHERE name_key = ?`, key).Scan(&id, &stored)
	if err == nil {
		return id, stored, nil
	}
	if !errors.Is(err, sql.ErrNoRows) {
		return "", "", err
	}

	id = newID()
	_, err = tx.Exec(
		`INSERT INTO players(id, name, name_key) VALUES(?, ?, ?) ON CONFLICT(name_key) DO NOTHING`,
		id, name, key,
	)
	if err != nil {
		return "", "", err
	}
	if err := tx.QueryRow(`SELECT id, name FROM players WHERE name_key = ?`, key).Scan(&id, &stored); err != nil {
		return "", "", err
	}
	return id, stored, nil
}

func normalizeGame(game *gameRecord) error {
	if game.ID <= 0 {
		return errors.New("missing id")
	}
	if game.FinishedAt <= 0 || game.FinishedAt > time.Now().Add(24*time.Hour).UnixMilli() {
		return errors.New("bad timestamp")
	}
	if game.StartScore < 2 || game.StartScore > 100000 {
		return errors.New("bad start score")
	}
	if len(game.Players) < 2 || len(game.Players) > maxPlayersPerGame {
		return errors.New("bad player count")
	}

	seenPlaces := make(map[int]bool, len(game.Players))
	for i := range game.Players {
		p := &game.Players[i]
		p.Name = strings.Join(strings.Fields(p.Name), " ")
		if p.Name == "" || len([]rune(p.Name)) > 40 {
			return errors.New("bad player name")
		}
		if p.Place < 1 || p.Place > len(game.Players) || seenPlaces[p.Place] {
			return errors.New("bad places")
		}
		seenPlaces[p.Place] = true
		if p.Darts < 0 || p.Points < 0 || p.Turns < 0 || p.Busts < 0 || p.Finishes < 0 ||
			p.BestTurn < 0 || p.BestCheckout < 0 || p.DoublesThrown < 0 ||
			p.DoublesHit < 0 || p.Bulls < 0 || p.Darts > 100000 || p.Points > 10000000 {
			return errors.New("bad stats")
		}
		if len(p.Hits) > maxHitEntries {
			return errors.New("too many hit entries")
		}
		for key, count := range p.Hits {
			if _, err := strconv.Atoi(key); err != nil || count < 0 || count > 100000 {
				return errors.New("bad hits")
			}
		}
	}
	return nil
}

func newID() string {
	raw := make([]byte, 16)
	if _, err := rand.Read(raw); err != nil {
		return fmt.Sprintf("%d", time.Now().UnixNano())
	}
	return hex.EncodeToString(raw)
}

func withLogging(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		started := time.Now()
		rec := &statusRecorder{ResponseWriter: w, status: http.StatusOK}
		next.ServeHTTP(rec, r)
		log.Printf("%s %s %d %s", r.Method, r.URL.Path, rec.status, time.Since(started).Round(time.Millisecond))
	})
}

type statusRecorder struct {
	http.ResponseWriter
	status int
}

func (r *statusRecorder) WriteHeader(code int) {
	r.status = code
	r.ResponseWriter.WriteHeader(code)
}

func writeJSON(w http.ResponseWriter, status int, payload any) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(payload)
}

func httpError(w http.ResponseWriter, status int, message string) {
	writeJSON(w, status, map[string]string{"error": message})
}

func env(key, fallback string) string {
	if value := strings.TrimSpace(os.Getenv(key)); value != "" {
		return value
	}
	return fallback
}
