package net.marvinweber.simsli.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.MoneyOff
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import net.marvinweber.simsli.R
import net.marvinweber.simsli.domain.model.ItemPriceComparison

@Composable
fun EntryPriceCard(
    comparison: ItemPriceComparison?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    if (comparison == null) return

    val containerColor = when (comparison) {
        is ItemPriceComparison.BestPrice -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        is ItemPriceComparison.CheaperElsewhere -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
        is ItemPriceComparison.UnknownCurrentPrice -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    }

    val iconVector = when (comparison) {
        is ItemPriceComparison.BestPrice -> Icons.Outlined.AttachMoney
        is ItemPriceComparison.CheaperElsewhere -> Icons.Outlined.MoneyOff
        is ItemPriceComparison.UnknownCurrentPrice -> Icons.AutoMirrored.Outlined.HelpOutline
        else -> Icons.Outlined.Payments
    }

    val iconTint = when (comparison) {
        is ItemPriceComparison.BestPrice -> Color(0xFF2E7D32)
        is ItemPriceComparison.CheaperElsewhere -> Color(0xFFD32F2F)
        is ItemPriceComparison.UnknownCurrentPrice -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val ref = comparison.referenceSize
    val refSuffix = if (!ref.isNullOrBlank()) " / ${ref.trim()}" else ""

    val mainText = when (comparison) {
        is ItemPriceComparison.BestPrice -> {
            if (comparison.tiedStoreNames.isNotEmpty()) {
                stringResource(
                    R.string.price_indicator_best_price_tied,
                    comparison.formattedCurrentPrice,
                    refSuffix,
                    comparison.tiedStoreNames.joinToString(", ")
                )
            } else {
                stringResource(R.string.price_indicator_best_price_detail, comparison.formattedCurrentPrice, refSuffix)
            }
        }
        is ItemPriceComparison.CheaperElsewhere -> {
            stringResource(
                R.string.price_indicator_cheaper_detail,
                comparison.cheapestStoreName,
                comparison.formattedCheapestPrice,
                comparison.formattedCurrentPrice,
                refSuffix
            )
        }
        is ItemPriceComparison.UnknownCurrentPrice -> {
            stringResource(R.string.price_indicator_no_price_current_title, comparison.currentStoreName)
        }
        is ItemPriceComparison.GeneralPriceInfo -> {
            stringResource(R.string.price_indicator_from_price, comparison.formattedCheapestPrice, refSuffix, comparison.cheapestStoreName)
        }
        is ItemPriceComparison.NoPriceAtAll -> {
            stringResource(R.string.price_indicator_no_prices)
        }
    }

    val subText = when (comparison) {
        is ItemPriceComparison.UnknownCurrentPrice -> {
            stringResource(
                R.string.price_indicator_no_price_current_detail,
                comparison.knownCheapestStoreName,
                comparison.formattedKnownCheapestPrice,
                refSuffix
            )
        }
        is ItemPriceComparison.NoPriceAtAll -> {
            stringResource(R.string.price_indicator_no_prices_hint)
        }
        else -> {
            stringResource(R.string.price_indicator_tap_to_manage)
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = iconVector,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = iconTint
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mainText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (onClick != null) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
