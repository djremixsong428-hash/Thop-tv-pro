package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

// Dedicated dark navy + neon palette (zero GPU blur — lightweight layered borders for Fire TV Stick Lite)
private val NavyBgStart = Color(0xFF060B18)
private val NavyBgEnd = Color(0xFF0B1429)
private val NavyCardBg = Color(0xFF0E1830)
private val NavyCardFocusedBg = Color(0xFF152447)

private val NeonBlue = Color(0xFF38BDF8)
private val NeonPurple = Color(0xFFA855F7)
private val NeonTeal = Color(0xFF2DD4BF)

private val LabelSlate = Color(0xFF94A3B8)
private val TextCrisp = Color(0xFFF8FAFC)

private val OuterPanelShape = RoundedCornerShape(18.dp)
private val InnerCardShape = RoundedCornerShape(14.dp)

private val OuterBgBrush = Brush.linearGradient(listOf(NavyBgStart, NavyBgEnd))
private val OuterNeonBorderBrush = Brush.linearGradient(listOf(NeonBlue, NeonPurple, NeonTeal))
private val OuterNeonGlowBrush = Brush.linearGradient(
    listOf(
        NeonBlue.copy(alpha = 0.28f),
        NeonPurple.copy(alpha = 0.28f),
        NeonTeal.copy(alpha = 0.28f)
    )
)

/**
 * Lightweight, D-pad focusable About App section showcasing Security Core, Stream Protocol,
 * and Core Architects & Authors with dark navy surfaces and neon glowing borders.
 */
@Composable
fun AboutSystemCoreSection(modifier: Modifier = Modifier) {
    // Outer soft halo border mimics neon glow without expensive RenderEffect / blur shaders
    Box(
        modifier = modifier
            .widthIn(max = 760.dp)
            .fillMaxWidth()
            .clip(OuterPanelShape)
            .border(width = 3.dp, brush = OuterNeonGlowBrush, shape = OuterPanelShape)
            .padding(2.dp)
            .clip(OuterPanelShape)
            .background(OuterBgBrush)
            .border(width = 1.5.dp, brush = OuterNeonBorderBrush, shape = OuterPanelShape)
            .padding(20.dp)
            .testTag("about_system_core_section")
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 480.dp

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = stringResource(R.string.about_section_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextCrisp
                )

                // Top Row: SECURITY CORE & STREAM PROTOCOL
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SystemInfoNeonCard(
                            label = stringResource(R.string.about_security_core_label),
                            value = stringResource(R.string.about_security_core_value),
                            icon = Icons.Filled.Security,
                            accentColor = NeonBlue,
                            testTag = "about_security_core_card",
                            modifier = Modifier.weight(1f)
                        )
                        SystemInfoNeonCard(
                            label = stringResource(R.string.about_stream_protocol_label),
                            value = stringResource(R.string.about_stream_protocol_value),
                            icon = Icons.Filled.LiveTv,
                            accentColor = NeonTeal,
                            testTag = "about_stream_protocol_card",
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SystemInfoNeonCard(
                            label = stringResource(R.string.about_security_core_label),
                            value = stringResource(R.string.about_security_core_value),
                            icon = Icons.Filled.Security,
                            accentColor = NeonBlue,
                            testTag = "about_security_core_card",
                            modifier = Modifier.fillMaxWidth()
                        )
                        SystemInfoNeonCard(
                            label = stringResource(R.string.about_stream_protocol_label),
                            value = stringResource(R.string.about_stream_protocol_value),
                            icon = Icons.Filled.LiveTv,
                            accentColor = NeonTeal,
                            testTag = "about_stream_protocol_card",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Divider hairline tinted by neon gradient
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    NeonBlue.copy(alpha = 0.4f),
                                    NeonPurple.copy(alpha = 0.4f),
                                    NeonTeal.copy(alpha = 0.4f)
                                )
                            )
                        )
                )

                Text(
                    text = stringResource(R.string.about_architects_label),
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp),
                    fontWeight = FontWeight.Bold,
                    color = LabelSlate
                )

                // Authors Row: XZIST (Blue), Mr.Unknown (Purple), CyberSurma (Teal)
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AuthorNeonCard(
                            name = stringResource(R.string.about_author_xzist),
                            accentColor = NeonBlue,
                            testTag = "about_author_xzist",
                            modifier = Modifier.weight(1f)
                        )
                        AuthorNeonCard(
                            name = stringResource(R.string.about_author_mr_unknown),
                            accentColor = NeonPurple,
                            testTag = "about_author_mr_unknown",
                            modifier = Modifier.weight(1f)
                        )
                        AuthorNeonCard(
                            name = stringResource(R.string.about_author_cybersurma),
                            accentColor = NeonTeal,
                            testTag = "about_author_cybersurma",
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AuthorNeonCard(
                            name = stringResource(R.string.about_author_xzist),
                            accentColor = NeonBlue,
                            testTag = "about_author_xzist",
                            modifier = Modifier.fillMaxWidth()
                        )
                        AuthorNeonCard(
                            name = stringResource(R.string.about_author_mr_unknown),
                            accentColor = NeonPurple,
                            testTag = "about_author_mr_unknown",
                            modifier = Modifier.fillMaxWidth()
                        )
                        AuthorNeonCard(
                            name = stringResource(R.string.about_author_cybersurma),
                            accentColor = NeonTeal,
                            testTag = "about_author_cybersurma",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemInfoNeonCard(
    label: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    testTag: String,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val glowAlpha = if (isFocused) 0.55f else 0.24f
    val borderWidth = if (isFocused) 2.dp else 1.25.dp

    Box(
        modifier = modifier
            .heightIn(min = 76.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clip(InnerCardShape)
            .border(width = 2.5.dp, color = accentColor.copy(alpha = glowAlpha), shape = InnerCardShape)
            .padding(1.5.dp)
            .clip(InnerCardShape)
            .background(if (isFocused) NavyCardFocusedBg else NavyCardBg)
            .border(
                width = borderWidth,
                color = if (isFocused) Color.White else accentColor,
                shape = InnerCardShape
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(1.dp, accentColor.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextCrisp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AuthorNeonCard(
    name: String,
    accentColor: Color,
    testTag: String,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val glowAlpha = if (isFocused) 0.58f else 0.26f
    val borderWidth = if (isFocused) 2.dp else 1.25.dp

    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clip(InnerCardShape)
            .border(width = 2.5.dp, color = accentColor.copy(alpha = glowAlpha), shape = InnerCardShape)
            .padding(1.5.dp)
            .clip(InnerCardShape)
            .background(if (isFocused) NavyCardFocusedBg else NavyCardBg)
            .border(
                width = borderWidth,
                color = if (isFocused) Color.White else accentColor,
                shape = InnerCardShape
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Layered neon orb dot (zero GPU blur)
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TextCrisp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
