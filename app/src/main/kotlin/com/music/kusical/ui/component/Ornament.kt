package iad1tya.kusical.music.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import iad1tya.kusical.music.ui.theme.gothicSerif
import kotlin.random.Random

@Composable
fun OrnamentalDivider(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Canvas(modifier = modifier.fillMaxWidth().height(22.dp)) {
        val stroke = 1.dp.toPx()
        val midY = size.height / 2f
        val c = size.width / 2f
        val gap = 40.dp.toPx()
        val lineColor = color.copy(alpha = 0.5f)
        val accent = color.copy(alpha = 0.9f)

        drawLine(lineColor, Offset(0f, midY - 2.5.dp.toPx()), Offset(c - gap, midY - 2.5.dp.toPx()), strokeWidth = stroke)
        drawLine(lineColor, Offset(0f, midY + 2.5.dp.toPx()), Offset(c - gap, midY + 2.5.dp.toPx()), strokeWidth = stroke)
        drawLine(lineColor, Offset(c + gap, midY - 2.5.dp.toPx()), Offset(size.width, midY - 2.5.dp.toPx()), strokeWidth = stroke)
        drawLine(lineColor, Offset(c + gap, midY + 2.5.dp.toPx()), Offset(size.width, midY + 2.5.dp.toPx()), strokeWidth = stroke)

        drawLine(accent, Offset(c - gap + 8.dp.toPx(), midY), Offset(c - gap + 18.dp.toPx(), midY), strokeWidth = stroke)
        drawLine(accent, Offset(c + gap - 18.dp.toPx(), midY), Offset(c + gap - 8.dp.toPx(), midY), strokeWidth = stroke)

        val diamond = 3.5.dp.toPx()
        val dPath = Path()
        dPath.moveTo(c, midY - diamond)
        dPath.lineTo(c + diamond, midY)
        dPath.lineTo(c, midY + diamond)
        dPath.lineTo(c - diamond, midY)
        dPath.close()
        drawPath(dPath, accent)

        repeat(2) { i ->
            val sign = if (i == 0) -1 else 1
            val dx = 20.dp.toPx() * sign
            val d2 = 2.dp.toPx()
            val p = Path()
            p.moveTo(c + dx, midY - d2)
            p.lineTo(c + dx + d2, midY)
            p.lineTo(c + dx, midY + d2)
            p.lineTo(c + dx - d2, midY)
            p.close()
            drawPath(p, lineColor)
        }

        drawCircle(accent, radius = 1.5.dp.toPx(), center = Offset(c - gap - 6.dp.toPx(), midY))
        drawCircle(accent, radius = 1.5.dp.toPx(), center = Offset(c + gap + 6.dp.toPx(), midY))
    }
}

@Composable
fun OrnamentalMasthead(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    ink: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FiligreeCorner(modifier = Modifier.size(26.dp))
            Column(modifier = Modifier.weight(1f)) {
                subtitle?.let {
                    Text(
                        text = it.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text(
                    text = title.uppercase(),
                    fontFamily = gothicSerif,
                    fontWeight = FontWeight.Black,
                    fontSize = 34.sp,
                    letterSpacing = 8.sp,
                    color = ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            FiligreeCorner(
                modifier = Modifier
                    .size(26.dp)
                    .scale(scaleX = -1f, scaleY = 1f)
            )
        }
        OrnamentalDivider(
            modifier = Modifier.padding(top = 10.dp),
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
fun FiligreeCorner(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.dp.toPx()
        val corner = Offset(0f, size.height)
        for (i in 0 until 3) {
            val r = (9.dp + 5.dp * i).toPx()
            drawArc(
                color = color.copy(alpha = 0.55f - i * 0.12f),
                startAngle = 270f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(corner.x - r, corner.y - r),
                size = Size(r * 2, r * 2),
                style = Stroke(stroke),
            )
        }
        drawLine(
            color.copy(alpha = 0.7f),
            Offset(corner.x, corner.y + 6.dp.toPx()),
            Offset(corner.x, corner.y),
            strokeWidth = stroke,
        )
        drawCircle(
            color,
            radius = 1.5.dp.toPx(),
            center = Offset(corner.x + 3.dp.toPx(), corner.y - 3.dp.toPx()),
        )
    }
}

@Composable
fun HangingOrnament(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.dp.toPx()
        val c = size.width / 2f
        val chainLen = size.height * 0.55f
        drawLine(
            color.copy(alpha = 0.6f),
            Offset(c, 0f),
            Offset(c, chainLen),
            strokeWidth = stroke,
        )
        var y = 5.dp.toPx()
        while (y < chainLen) {
            drawCircle(
                color.copy(alpha = 0.5f),
                radius = 1.3.dp.toPx(),
                center = Offset(c, y),
            )
            y += 5.dp.toPx()
        }
        val bulbY = chainLen
        drawCircle(
            color,
            radius = 5.dp.toPx(),
            center = Offset(c, bulbY),
            style = Stroke(stroke),
        )
        drawCircle(color, radius = 1.8.dp.toPx(), center = Offset(c, bulbY))
        drawLine(
            color.copy(alpha = 0.6f),
            Offset(c - 9.dp.toPx(), bulbY + 4.dp.toPx()),
            Offset(c + 9.dp.toPx(), bulbY + 4.dp.toPx()),
            strokeWidth = stroke,
        )
        drawLine(
            color.copy(alpha = 0.6f),
            Offset(c - 9.dp.toPx(), bulbY + 4.dp.toPx()),
            Offset(c - 12.dp.toPx(), bulbY + 8.dp.toPx()),
            strokeWidth = stroke,
        )
        drawLine(
            color.copy(alpha = 0.6f),
            Offset(c + 9.dp.toPx(), bulbY + 4.dp.toPx()),
            Offset(c + 12.dp.toPx(), bulbY + 8.dp.toPx()),
            strokeWidth = stroke,
        )
    }
}

@Composable
fun ParchmentBackground(modifier: Modifier = Modifier) {
    val base = MaterialTheme.colorScheme.background
    val ink = MaterialTheme.colorScheme.onBackground
    Canvas(modifier = modifier) {
        drawRect(base)
        val rng = Random(0x1B2E3A)
        for (i in 0 until 600) {
            val x = rng.nextFloat() * size.width
            val y = rng.nextFloat() * size.height
            val r = 0.4f + rng.nextFloat() * 0.8f
            drawCircle(ink.copy(alpha = 0.035f), radius = r, center = Offset(x, y))
        }
        val inset = 8.dp.toPx()
        val stroke = 1.dp.toPx()
        drawRect(
            ink.copy(alpha = 0.10f),
            topLeft = Offset(inset, inset),
            size = Size(size.width - inset * 2, size.height - inset * 2),
            style = Stroke(stroke),
        )
        drawRect(
            ink.copy(alpha = 0.05f),
            topLeft = Offset(inset + 4.dp.toPx(), inset + 4.dp.toPx()),
            size = Size(
                size.width - (inset + 4.dp.toPx()) * 2,
                size.height - (inset + 4.dp.toPx()) * 2,
            ),
            style = Stroke(stroke),
        )
    }
}
