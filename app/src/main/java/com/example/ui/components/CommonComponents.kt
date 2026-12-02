package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Plumbing
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.BookingStatus
import com.example.data.KycStatus
import com.example.data.SupabaseConnectionState
import com.example.ui.theme.LocalSevaColors
import java.util.Locale

fun formatInr(amount: Double): String {
    return if (amount % 1.0 == 0.0) {
        "₹${String.format(Locale.US, "%,d", amount.toInt())}"
    } else {
        "₹${String.format(Locale.US, "%,.2f", amount)}"
    }
}

fun categoryIconFor(iconKey: String): ImageVector = when (iconKey.lowercase()) {
    "bolt" -> Icons.Rounded.Bolt
    "ac" -> Icons.Rounded.AcUnit
    "plumbing" -> Icons.Rounded.Plumbing
    "laptop" -> Icons.Rounded.LaptopMac
    "local_shipping" -> Icons.Rounded.LocalShipping
    "cleaning" -> Icons.Rounded.CleaningServices
    "school" -> Icons.Rounded.School
    else -> Icons.Rounded.Build
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    leadingDot: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (leadingDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(contentColor)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun KycStatusPill(status: KycStatus, modifier: Modifier = Modifier) {
    val seva = LocalSevaColors.current
    val (bg, fg) = when (status) {
        KycStatus.APPROVED -> seva.successContainer to seva.onSuccessContainer
        KycStatus.PENDING -> seva.warningContainer to seva.onWarningContainer
        KycStatus.REJECTED -> seva.dangerContainer to seva.onDangerContainer
    }
    StatusPill(text = status.label, containerColor = bg, contentColor = fg, modifier = modifier, leadingDot = true)
}

@Composable
fun BookingStatusPill(status: BookingStatus, modifier: Modifier = Modifier) {
    val seva = LocalSevaColors.current
    val cs = MaterialTheme.colorScheme
    val (bg, fg) = when (status) {
        BookingStatus.REQUESTED -> cs.primaryContainer to cs.onPrimaryContainer
        BookingStatus.ASSIGNED, BookingStatus.IN_PROGRESS -> seva.warningContainer to seva.onWarningContainer
        BookingStatus.AWAITING_PAYMENT -> cs.secondaryContainer to cs.onSecondaryContainer
        BookingStatus.STUCK -> seva.dangerContainer to seva.onDangerContainer
        BookingStatus.COMPLETED -> seva.successContainer to seva.onSuccessContainer
        BookingStatus.CANCELLED, BookingStatus.FORCE_CANCELLED -> cs.surfaceVariant to cs.onSurfaceVariant
    }
    StatusPill(text = status.label, containerColor = bg, contentColor = fg, modifier = modifier, leadingDot = true)
}

@Composable
fun SupabaseStatusChip(
    connectionState: SupabaseConnectionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val seva = LocalSevaColors.current
    val (label, bg, fg) = when (connectionState) {
        SupabaseConnectionState.CONNECTED -> Triple("Supabase Live", seva.successContainer, seva.onSuccessContainer)
        SupabaseConnectionState.TESTING -> Triple("Testing...", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        SupabaseConnectionState.ERROR -> Triple("Setup Needed", seva.dangerContainer, seva.onDangerContainer)
        SupabaseConnectionState.DEMO_FALLBACK -> Triple("Demo Mode", seva.warningContainer, seva.onWarningContainer)
    }

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = fg
            )
        }
    }
}

@Composable
fun HybridAssetImage(
    uriOrUrl: String?,
    @DrawableRes fallbackResId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    if (!uriOrUrl.isNullOrBlank()) {
        AsyncImage(
            model = uriOrUrl,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
            placeholder = painterResource(id = fallbackResId),
            error = painterResource(id = fallbackResId)
        )
    } else {
        Image(
            painter = painterResource(id = fallbackResId),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    }
}

@Composable
fun SectionHeaderRow(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun CategoryIconBadge(
    iconKey: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = categoryIconFor(iconKey),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(22.dp)
        )
    }
}
