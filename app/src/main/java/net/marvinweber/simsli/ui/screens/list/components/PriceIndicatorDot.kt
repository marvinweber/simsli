package net.marvinweber.simsli.ui.screens.list.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.MoneyOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import net.marvinweber.simsli.R
import net.marvinweber.simsli.domain.model.ItemPriceComparison

@Composable
fun PriceIndicatorDot(
    comparison: ItemPriceComparison?,
    modifier: Modifier = Modifier
) {
    when (comparison) {
        is ItemPriceComparison.BestPrice -> {
            val desc = stringResource(R.string.price_indicator_best_price_desc, comparison.formattedCurrentPrice)
            Box(
                modifier = modifier
                    .size(16.dp)
                    .semantics { contentDescription = desc },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.AttachMoney,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = Color(0xFF2E7D32)
                )
            }
        }
        is ItemPriceComparison.CheaperElsewhere -> {
            val desc = stringResource(
                R.string.price_indicator_cheaper_at_desc,
                comparison.cheapestStoreName,
                comparison.formattedCheapestPrice
            )
            Box(
                modifier = modifier
                    .size(16.dp)
                    .semantics { contentDescription = desc },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.MoneyOff,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = Color(0xFFD32F2F)
                )
            }
        }
        is ItemPriceComparison.UnknownCurrentPrice -> {
            val desc = stringResource(
                R.string.price_indicator_no_price_current_desc,
                comparison.currentStoreName,
                comparison.knownCheapestStoreName,
                comparison.formattedKnownCheapestPrice
            )
            Box(
                modifier = modifier
                    .size(16.dp)
                    .semantics { contentDescription = desc },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
        else -> Unit
    }
}
