package net.marvinweber.simsli.domain.model

/**
 * Result of comparing an item's price at the currently selected store against
 * its prices at other candidate stores.
 */
sealed interface ItemPriceComparison {
    val referenceSize: String?

    /** Current store has the lowest price (or tied with others). */
    data class BestPrice(
        val currentPriceMinor: Long,
        val formattedCurrentPrice: String,
        val currentStoreName: String,
        val tiedStoreNames: List<String> = emptyList(),
        override val referenceSize: String? = null
    ) : ItemPriceComparison

    /** Current store has a price, but another candidate store is cheaper. */
    data class CheaperElsewhere(
        val currentPriceMinor: Long,
        val formattedCurrentPrice: String,
        val currentStoreName: String,
        val cheapestStoreName: String,
        val cheapestPriceMinor: Long,
        val formattedCheapestPrice: String,
        override val referenceSize: String? = null
    ) : ItemPriceComparison

    /** Current store has no price, but at least one other candidate store has a price. */
    data class UnknownCurrentPrice(
        val currentStoreName: String,
        val knownCheapestStoreName: String,
        val knownCheapestPriceMinor: Long,
        val formattedKnownCheapestPrice: String,
        override val referenceSize: String? = null
    ) : ItemPriceComparison

    /** No candidate store has a price (or no store filter is active and item has no prices). */
    data class NoPriceAtAll(
        val currentStoreName: String? = null,
        override val referenceSize: String? = null
    ) : ItemPriceComparison

    /** Unfiltered view (StoreFilter.All or ByGroup) when prices exist on candidate stores. */
    data class GeneralPriceInfo(
        val cheapestStoreName: String,
        val cheapestPriceMinor: Long,
        val formattedCheapestPrice: String,
        override val referenceSize: String? = null
    ) : ItemPriceComparison
}
