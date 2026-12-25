package dev.laniakea.darts.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.laniakea.darts.R
import dev.laniakea.darts.data.PlayerStore
import java.util.Locale

/** Manifest localeConfig tags, each shown under its own name. */
val LanguageOptions = listOf(
    "en" to "English",
    "ru" to "Русский",
    "es" to "Español",
    "zh-CN" to "简体中文",
    "hi" to "हिन्दी",
)

/**
 * Applies the stored language override to the activity's resources. A null tag
 * (the default) means "follow the system", so the context passes through.
 */
object LocaleSupport {
    fun wrap(base: Context, tag: String?): Context {
        if (tag == null) {
            Locale.setDefault(base.resources.configuration.locales[0])
            return base
        }
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}

/**
 * Small inline link showing the current language; opens a picker. On pick the
 * activity is recreated so every resource is reloaded in the new locale.
 */
@Composable
fun LanguageLink(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember { PlayerStore(context.applicationContext) }
    var selected by remember { mutableStateOf(store.loadLanguage()) }
    var open by rememberSaveable { mutableStateOf(false) }

    val label = stringResource(R.string.language)
    val systemLabel = stringResource(R.string.language_system)

    fun pick(tag: String?) {
        store.saveLanguage(tag)
        selected = tag
        open = false
        context.findActivity()?.recreate()
    }

    Text(
        text = label,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { open = true }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        fontSize = 12.sp,
        color = Muted,
    )

    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            containerColor = Card,
            title = {
                Text(
                    text = label,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = InkStrong,
                )
            },
            text = {
                Column {
                    LanguageOption(systemLabel, selected == null) { pick(null) }
                    LanguageOptions.forEach { (tag, name) ->
                        LanguageOption(name, selected == tag) { pick(tag) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { open = false }) {
                    Text(stringResource(R.string.cancel), color = Muted)
                }
            },
        )
    }
}

@Composable
private fun LanguageOption(name: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            modifier = Modifier.weight(1f),
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) Accent else Ink,
        )
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = Accent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun Context.findActivity(): Activity? {
    var ctx: Context = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
