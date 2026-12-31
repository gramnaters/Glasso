package app.tiviate.ui.player

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import app.tiviate.ui.components.FocusSurface
import app.tiviate.ui.glass.nuvioCardGlass

/**
 * Centered transport controls for the phone fullscreen player, proportioned like the reference
 * liquid-glass player: two 64 dp skip discs and one dominant 76 dp play/pause disc.
 */
@Composable
fun PlayerCenterTransport(
    paused: Boolean,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onForward: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        TransportDisc(
            icon = Icons.Rounded.Replay10,
            label = "Back 10 seconds",
            tag = "player_center_back",
            size = 64.dp,
            iconSize = 30.dp,
            onClick = onBack,
        )
        TransportDisc(
            icon = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
            label = if (paused) "Play" else "Pause",
            tag = "player_center_playpause",
            size = 78.dp,
            iconSize = 42.dp,
            primary = true,
            onClick = onPlayPause,
        )
        TransportDisc(
            icon = Icons.Rounded.Forward10,
            label = "Forward 10 seconds",
            tag = "player_center_forward",
            size = 64.dp,
            iconSize = 30.dp,
            onClick = onForward,
        )
    }
}

@Composable
private fun TransportDisc(
    icon: ImageVector,
    label: String,
    tag: String,
    size: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
    primary: Boolean = false,
) {
    FocusSurface(
        onClick = onClick,
        modifier = Modifier
            .size(size)
            .nuvioCardGlass(
                shape = CircleShape,
                tint = if (primary) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.11f),
                fallback = Color(0xCC171C26),
                blurRadius = 24.dp,
            )
            .border(1.dp, Color.White.copy(alpha = if (primary) 0.28f else 0.16f), CircleShape)
            .testTag(tag),
        shape = CircleShape,
        scale = 1.06f,
        container = Color.Transparent,
        focusedContainer = Color.White.copy(alpha = 0.24f),
    ) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(iconSize))
        }
    }
}
