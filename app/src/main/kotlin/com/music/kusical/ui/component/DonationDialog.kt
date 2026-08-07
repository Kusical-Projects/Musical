
package iad1tya.kusical.music.ui.component

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import iad1tya.kusical.music.BuildConfig
import iad1tya.kusical.music.R
import iad1tya.kusical.music.ui.theme.gothicSerif
import kotlinx.coroutines.delay

const val DONATE_QR_ASSET_PATH = "images/donate_qr.png"

@Composable
fun rememberDonateQrBitmap(): Bitmap? {
    val context = LocalContext.current
    return remember(DONATE_QR_ASSET_PATH) {
        runCatching {
            context.assets.open(DONATE_QR_ASSET_PATH).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }
}

@Composable
fun DonationDialog(
    onDismissed: () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    var hasShown by remember { mutableStateOf(false) }
    var dismissed by remember { mutableStateOf(false) }
    var zoomed by remember { mutableStateOf(false) }

    val qr = rememberDonateQrBitmap()

    fun dismiss() {
        if (dismissed) return
        dismissed = true
        zoomed = false
        visible = false
    }

    LaunchedEffect(Unit) {
        visible = true
    }

    Dialog(
        onDismissRequest = { dismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedVisibility(
                visible = visible && !zoomed,
                enter = fadeIn(animationSpec = tween(350)) + scaleIn(
                    initialScale = 0.95f,
                    animationSpec = tween(350),
                ),
                exit = fadeOut(animationSpec = tween(260)) + slideOutVertically(
                    targetOffsetY = { it / 14 },
                    animationSpec = tween(260),
                ),
            ) {
                DonationParchmentCard(
                    qr = qr,
                    onTapQr = { zoomed = true },
                    onSupport = {
                        zoomed = true
                    },
                    onMaybeLater = { dismiss() },
                )
            }

            AnimatedVisibility(
                visible = visible && zoomed,
                enter = fadeIn(animationSpec = tween(260)),
                exit = fadeOut(animationSpec = tween(220)),
            ) {
                qr?.let {
                    DonationQrZoomDialog(
                        qrBitmap = it,
                        onDismiss = { zoomed = false },
                    )
                }
            }
        }

        LaunchedEffect(visible) {
            if (visible) {
                hasShown = true
            } else if (hasShown) {
                delay(280)
                onDismissed()
            }
        }
    }
}

@Composable
private fun DonationParchmentCard(
    qr: Bitmap?,
    onTapQr: () -> Unit,
    onSupport: () -> Unit,
    onMaybeLater: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val ink = scheme.onSurface
    val accent = scheme.primary

    Surface(
        modifier = Modifier
            .widthIn(max = 460.dp)
            .fillMaxHeight(0.94f)
            .shadow(18.dp, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = scheme.background,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        shadowElevation = 18.dp,
    ) {
        Box {
            ParchmentBackground(modifier = Modifier.fillMaxSize())

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.06f)),
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FiligreeCorner(modifier = Modifier.size(26.dp), color = accent)
                    HangingOrnament(modifier = Modifier.size(20.dp, 30.dp), color = accent)
                    FiligreeCorner(
                        modifier = Modifier
                            .size(26.dp)
                            .scale(scaleX = -1f, scaleY = 1f),
                        color = accent,
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainer)
                        .border(1.dp, scheme.outlineVariant, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .clip(CircleShape)
                            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_launcher_nobg),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Thank you for trying the app.",
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    letterSpacing = 2.sp,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Buy Me a Monster",
                    fontFamily = gothicSerif,
                    fontWeight = FontWeight.Black,
                    fontSize = 28.sp,
                    letterSpacing = 2.sp,
                    color = ink,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Every Monster fuels another feature.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(12.dp))

                OrnamentalDivider(color = accent)

                Spacer(modifier = Modifier.height(16.dp))

                DonationQrCard(qr = qr, onTap = onTapQr)

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Tap the code to enlarge",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(14.dp))

                DonationBodyText(
                    text = "If this app has made your music experience better, consider supporting its development.",
                )
                Spacer(modifier = Modifier.height(8.dp))
                DonationBodyText(
                    text = "Your support helps keep the project independent, ad-free, and continuously improving.",
                )
                Spacer(modifier = Modifier.height(8.dp))
                DonationBodyText(
                    text = "Every contribution\u2014big or small\u2014is genuinely appreciated.",
                )

                Spacer(modifier = Modifier.height(16.dp))

                OrnamentalDivider(color = accent)

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DonationButton(
                        text = "MAYBE LATER",
                        onClick = onMaybeLater,
                        modifier = Modifier.weight(1f),
                        primary = false,
                    )
                    DonationButton(
                        text = "SUPPORT DEVELOPMENT",
                        onClick = onSupport,
                        modifier = Modifier.weight(1f),
                        primary = true,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "100% optional \u2022 No features are locked behind donations.",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Made with passion, caffeine, and countless late nights.",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun DonationBodyText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        lineHeight = 18.sp,
    )
}

@Composable
private fun DonationQrCard(
    qr: Bitmap?,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val elevation by animateDpAsState(
        targetValue = if (isPressed) 10.dp else 3.dp,
        animationSpec = tween(120),
        label = "donationQrElevation",
    )

    Box(
        modifier = modifier
            .shadow(elevation, RoundedCornerShape(20.dp), clip = false)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .border(1.dp, Color(0xFFD3CDBF), RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onTap,
            )
            .padding(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(196.dp)
                .border(1.dp, Color(0xFFE9E4D8), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (qr != null) {
                Image(
                    bitmap = qr.asImageBitmap(),
                    contentDescription = "Donation QR code",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_launcher_nobg),
                    contentDescription = null,
                    modifier = Modifier.size(80.dp),
                    tint = Color(0xFF9A9486),
                )
            }
        }
    }
}

@Composable
fun DonationQrZoomDialog(
    qrBitmap: Bitmap,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFD3CDBF)),
                shadowElevation = 18.dp,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(20.dp),
                ) {
                    Text(
                        text = "SCAN TO SUPPORT",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF3B3830),
                        letterSpacing = 2.sp,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "Donation QR code enlarged",
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 340.dp)
                            .size(320.dp)
                            .border(1.dp, Color(0xFFE9E4D8), RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Fit,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF3B3830),
                    )
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
            DonationButton(
                text = "CLOSE",
                onClick = onDismiss,
                primary = false,
            )
        }
    }
}

@Composable
fun DonationButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val base = if (primary) scheme.primary else scheme.surfaceContainerLowest
    val pressed = if (primary) {
        lerp(scheme.primary, Color.White, 0.22f)
    } else {
        lerp(scheme.surfaceContainerLowest, Color.White, 0.14f)
    }
    val container by animateColorAsState(
        targetValue = if (isPressed) pressed else base,
        animationSpec = tween(120),
        label = "donationButtonColor",
    )
    val contentColor = if (primary) scheme.onPrimary else scheme.onSurface

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(container)
            .border(1.dp, scheme.outlineVariant, RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontFamily = gothicSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            letterSpacing = 1.sp,
            color = contentColor,
            textAlign = TextAlign.Center,
        )
    }
}
