package dev.laniakea.darts.model

enum class KeypadLayout(val columns: Int, val random: Boolean, val slider: Boolean = false) {
    Columns4(4, false),
    Columns3(3, false),
    Columns4Random(4, true),
    Columns3Random(3, true),
    Slider(0, false, slider = true);

    val free: Boolean get() = random
}
