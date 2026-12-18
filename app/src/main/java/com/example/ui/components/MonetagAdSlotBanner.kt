package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AdSettingRecord
import com.example.model.MonetagPlacement
import com.example.ui.theme.*

/**
 * Play-Policy-compliant Monetag Direct Link / Zone banner slot.
 * Placed ONLY on non-gameplay screens (Home, Lobby, Store, Post-Match Result).
 * Strictly NEVER rendered on LudoGameScreen or SnakeLudoGameScreen.
 */
@Composable
fun MonetagAdSlotBanner(
    config: AdSettingRecord?,
    onTriggered: (placement: MonetagPlacement, clicked: Boolean, errorMessage: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (config == null || !config.enabled) return
    val hasTarget = config.directLinkUrl.isNotBlank() || config.zoneId.isNotBlank()
    if (!hasTarget) return

    val context = LocalContext.current

    LaunchedEffect(config.id, config.placement) {
        onTriggered(config.placement, false, null)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(GlassSurfaceCard, Color(0xFF0A2438))
                )
            )
            .border(1.dp, NeonGreenPrimary.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .clickable {
                val targetUrl = config.directLinkUrl.trim()
                if (targetUrl.startsWith("https://", ignoreCase = true) ||
                    targetUrl.startsWith("http://", ignoreCase = true)
                ) {
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                        onTriggered(config.placement, true, null)
                    }.onFailure { err ->
                        onTriggered(config.placement, false, err.localizedMessage ?: "Unable to open link")
                    }
                } else {
                    onTriggered(config.placement, true, null)
                }
            }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("monetag_slot_${config.placement.name.lowercase()}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(NeonGreenPrimary.copy(alpha = 0.16f))
                    .border(1.dp, NeonGreenPrimary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Campaign,
                    contentDescription = "Sponsored Offer",
                    tint = NeonGreenGlow,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(PrimaryGold.copy(alpha = 0.2f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (config.testMode) "AD TEST" else "SPONSORED",
                            color = PrimaryGold,
                            fontSize = 8.sp,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = config.placement.title,
                        color = TextWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (config.zoneId.isNotBlank()) "Monetag Zone #${config.zoneId} • Tap to open" else "Monetag Direct Offer • Tap to view",
                    color = TextMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = "Open Offer",
            tint = NeonGreenGlow,
            modifier = Modifier.size(18.dp)
        )
    }
}
