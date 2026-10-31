package net.marvinweber.simsli.domain.util

import java.util.Locale
import net.marvinweber.simsli.domain.model.Item
import net.marvinweber.simsli.domain.model.ItemPriceComparison
import net.marvinweber.simsli.domain.model.ItemStore
import net.marvinweber.simsli.domain.model.ItemStoreGroup
import net.marvinweber.simsli.domain.model.Store
import net.marvinweber.simsli.domain.model.StoreFilter

object PriceComparison {

    /**
     * Evaluates price comparison for an item at the currently active store filter.
     */
    fun compute(
        item: Item,
        stores: List<Store>,
        itemStores: List<ItemStore>,
        itemStoreGroups: List<ItemStoreGroup>,
        storeFilter: StoreFilter,
        favoriteOnly: Boolean = false,
        currencyCode: String = "EUR",
        locale: Locale = Locale.getDefault()
    ): ItemPriceComparison {
        val candidateStoreIds = EffectiveStoreSet.forItem(item.id, itemStores, itemStoreGroups, stores)
        val favoriteStoreIds = if (favoriteOnly) {
            EffectiveStoreSet.computeFavorites(itemStores)[item.id].orEmpty()
        } else {
            emptySet()
        }
        val effectiveStoreIds = if (favoriteOnly && favoriteStoreIds.isNotEmpty()) {
            candidateStoreIds.intersect(favoriteStoreIds)
        } else {
            candidateStoreIds
        }

        val candidateStores = stores.filter { it.id in effectiveStoreIds }

        if (storeFilter is StoreFilter.ByStore) {
            val currentStore = stores.firstOrNull { it.id == storeFilter.storeId }
                ?: return ItemPriceComparison.NoPriceAtAll(null)

            val currentPrice = itemStores
                .firstOrNull { it.itemId == item.id && it.storeId == currentStore.id }
                ?.priceMinor

            val otherStoresWithPrice = candidateStores
                .filter { it.id != currentStore.id }
                .mapNotNull { store ->
                    val price = itemStores
                        .firstOrNull { it.itemId == item.id && it.storeId == store.id }
                        ?.priceMinor
                    if (price != null) store to price else null
                }
                .sortedWith(compareBy({ it.second }, { it.first.sortOrder }))

            if (currentPrice != null) {
                val formattedCurrent = PriceFormat.format(currentPrice, currencyCode, locale)
                if (otherStoresWithPrice.isEmpty()) {
                    return ItemPriceComparison.BestPrice(
                        currentPriceMinor = currentPrice,
                        formattedCurrentPrice = formattedCurrent,
                        currentStoreName = currentStore.name,
                        referenceSize = item.referenceSize
                    )
                }
                val (cheapestOtherStore, cheapestOtherPrice) = otherStoresWithPrice.first()
                return when {
                    currentPrice < cheapestOtherPrice -> {
                        ItemPriceComparison.BestPrice(
                            currentPriceMinor = currentPrice,
                            formattedCurrentPrice = formattedCurrent,
                            currentStoreName = currentStore.name,
                            referenceSize = item.referenceSize
                        )
                    }
                    currentPrice == cheapestOtherPrice -> {
                        val tiedNames = otherStoresWithPrice
                            .filter { it.second == currentPrice }
                            .map { it.first.name }
                        ItemPriceComparison.BestPrice(
                            currentPriceMinor = currentPrice,
                            formattedCurrentPrice = formattedCurrent,
                            currentStoreName = currentStore.name,
                            tiedStoreNames = tiedNames,
                            referenceSize = item.referenceSize
                        )
                    }
                    else -> {
                        ItemPriceComparison.CheaperElsewhere(
                            currentPriceMinor = currentPrice,
                            formattedCurrentPrice = formattedCurrent,
                            currentStoreName = currentStore.name,
                            cheapestStoreName = cheapestOtherStore.name,
                            cheapestPriceMinor = cheapestOtherPrice,
                            formattedCheapestPrice = PriceFormat.format(cheapestOtherPrice, currencyCode, locale),
                            referenceSize = item.referenceSize
                        )
                    }
                }
            } else {
                return if (otherStoresWithPrice.isNotEmpty()) {
                    val (cheapestOtherStore, cheapestOtherPrice) = otherStoresWithPrice.first()
                    ItemPriceComparison.UnknownCurrentPrice(
                        currentStoreName = currentStore.name,
                        knownCheapestStoreName = cheapestOtherStore.name,
                        knownCheapestPriceMinor = cheapestOtherPrice,
                        formattedKnownCheapestPrice = PriceFormat.format(cheapestOtherPrice, currencyCode, locale),
                        referenceSize = item.referenceSize
                    )
                } else {
                    ItemPriceComparison.NoPriceAtAll(currentStoreName = currentStore.name, referenceSize = item.referenceSize)
                }
            }
        } else {
            val allCandidatePrices = candidateStores
                .mapNotNull { store ->
                    val price = itemStores
                        .firstOrNull { it.itemId == item.id && it.storeId == store.id }
                        ?.priceMinor
                    if (price != null) store to price else null
                }
                .sortedWith(compareBy({ it.second }, { it.first.sortOrder }))

            return if (allCandidatePrices.isNotEmpty()) {
                val (cheapestStore, cheapestPrice) = allCandidatePrices.first()
                ItemPriceComparison.GeneralPriceInfo(
                    cheapestStoreName = cheapestStore.name,
                    cheapestPriceMinor = cheapestPrice,
                    formattedCheapestPrice = PriceFormat.format(cheapestPrice, currencyCode, locale),
                    referenceSize = item.referenceSize
                )
            } else {
                ItemPriceComparison.NoPriceAtAll(null, referenceSize = item.referenceSize)
            }
        }
    }
}
