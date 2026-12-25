package dev.laniakea.darts.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TargetMark(size: Dp = 24.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val d = this.size.minDimension
        val center = Offset(d / 2f, d / 2f)
        fun disc(radiusFraction: Float, color: Color) =
            drawCircle(color = color, radius = d * radiusFraction, center = center)

        disc(0.50f, Accent)
        disc(0.36f, Color.White)
        disc(0.22f, Accent)
        disc(0.10f, Color.White)
        disc(0.045f, InkStrong)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color = Muted) {
    Text(text = text, modifier = modifier, style = MaterialTheme.typography.labelSmall, color = color)
}

@Composable
fun PlaceBadge(
    place: Int,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    size: Dp = 22.dp,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(if (filled) Accent else Bg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = place.toString(),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (filled) Color.White else InkStrong,
        )
    }
}

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .height(54.dp)
            .clip(shape)
            .background(if (enabled) Accent else Color(0xFFC9D0D6))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
        )
    }
}

/** Short vibration confirming a counted throw; call when a dart/hit is registered. */
@Composable
fun rememberThrowVibration(): () -> Unit {
    val context = LocalContext.current
    return remember(context) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager =
                context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            manager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        {
            vibrator.vibrate(
                VibrationEffect.createOneShot(30L, VibrationEffect.DEFAULT_AMPLITUDE),
            )
        }
    }
}
