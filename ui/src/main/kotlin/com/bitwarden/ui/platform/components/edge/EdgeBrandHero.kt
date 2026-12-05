package com.bitwarden.ui.platform.components.edge

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.bitwarden.ui.platform.components.util.rememberVectorPainter
import com.bitwarden.ui.platform.resource.BitwardenDrawable
import com.bitwarden.ui.platform.resource.BitwardenString
import com.bitwarden.ui.platform.theme.BitwardenTheme

/**
 * Edge IT Vault: the branded header card shown at the top of the sign-in, work-account sign-in
 * and unlock screens. A navy-to-royal gradient with soft glows (the same look as the
 * vault.edgeitky.com sign-in page), the padlock logo in a frosted circle, and the product name.
 *
 * The colors are fixed brand colors on purpose, so the card looks the same in light, dark and
 * dynamic themes.
 *
 * @param modifier The [Modifier] to be applied to the card.
 * @param showTagline Whether to show the short line under the product name.
 */
@Composable
fun EdgeBrandHero(
    modifier: Modifier = Modifier,
    showTagline: Boolean = true,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .clip(shape = RoundedCornerShape(size = 28.dp))
            .background(brush = Brush.linearGradient(colors = EdgeBrandColors.heroGradient))
            .drawBehind {
                // Two soft glows give the card depth.
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(EdgeBrandColors.glowBlue, Color.Transparent),
                        center = Offset(x = size.width * 0.85f, y = size.height * 0.1f),
                        radius = size.width * 0.6f,
                    ),
                    radius = size.width * 0.6f,
                    center = Offset(x = size.width * 0.85f, y = size.height * 0.1f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(EdgeBrandColors.glowLight, Color.Transparent),
                        center = Offset(x = size.width * 0.1f, y = size.height),
                        radius = size.width * 0.45f,
                    ),
                    radius = size.width * 0.45f,
                    center = Offset(x = size.width * 0.1f, y = size.height),
                )
            }
            .padding(vertical = 28.dp, horizontal = 20.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(size = 104.dp)
                    .clip(shape = CircleShape)
                    .background(color = EdgeBrandColors.frost)
                    .border(width = 1.dp, color = EdgeBrandColors.frostBorder, shape = CircleShape),
            ) {
                Image(
                    painter = rememberVectorPainter(id = BitwardenDrawable.logo_bitwarden),
                    contentDescription = null,
                    modifier = Modifier.size(size = 76.dp),
                )
            }
            Spacer(modifier = Modifier.height(height = 16.dp))
            Text(
                text = stringResource(id = BitwardenString.edge_it_vault_name),
                style = BitwardenTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            if (showTagline) {
                Spacer(modifier = Modifier.height(height = 4.dp))
                Text(
                    text = stringResource(
                        id = BitwardenString.edge_your_passwords_kept_safe_by_edge_it,
                    ),
                    style = BitwardenTheme.typography.bodyMedium,
                    color = EdgeBrandColors.taglineText,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Edge IT brand colors used by [EdgeBrandHero].
 */
private object EdgeBrandColors {
    val heroGradient: List<Color> = listOf(
        Color(color = 0xFF06004F),
        Color(color = 0xFF0707A8),
        Color(color = 0xFF2B47C9),
    )
    val glowBlue: Color = Color(color = 0x80436BE2)
    val glowLight: Color = Color(color = 0x40A9BCF5)
    val frost: Color = Color(color = 0x26FFFFFF)
    val frostBorder: Color = Color(color = 0x40FFFFFF)
    val taglineText: Color = Color(color = 0xFFD6DFFB)
}

@Preview
@Composable
private fun EdgeBrandHero_preview() {
    BitwardenTheme {
        EdgeBrandHero()
    }
}
