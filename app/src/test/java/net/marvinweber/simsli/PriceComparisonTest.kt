package net.marvinweber.simsli

import java.time.Instant
import java.util.Locale
import net.marvinweber.simsli.domain.model.Item
import net.marvinweber.simsli.domain.model.ItemPriceComparison
import net.marvinweber.simsli.domain.model.ItemStore
import net.marvinweber.simsli.domain.model.ItemStoreMembership
import net.marvinweber.simsli.domain.model.ItemType
import net.marvinweber.simsli.domain.model.Store
import net.marvinweber.simsli.domain.model.StoreFilter
import net.marvinweber.simsli.domain.util.PriceComparison
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceComparisonTest {

    private val now = Instant.now()
    private val item = Item("i1", "hh1", "Milch", referenceSize = "1 l", createdAt = now, updatedAt = now)
    private val rewe = Store("s-rewe", "hh1", "REWE", 1f, null, now, now)
    private val aldi = Store("s-aldi", "hh1", "Aldi", 2f, null, now, now)
    private val dm = Store("s-dm", "hh1", "dm", 3f, null, now, now)
    private val stores = listOf(rewe, aldi, dm)

    @Test
    fun `best price when current store is strictly cheaper`() {
        val itemStores = listOf(
            ItemStore("i1", "s-rewe", ItemStoreMembership.MEMBER, priceMinor = 109L, createdAt = now),
            ItemStore("i1", "s-aldi", ItemStoreMembership.MEMBER, priceMinor = 119L, createdAt = now)
        )
        val result = PriceComparison.compute(
            item = item,
            stores = stores,
            itemStores = itemStores,
            itemStoreGroups = emptyList(),
            storeFilter = StoreFilter.ByStore("s-rewe"),
            currencyCode = "EUR",
            locale = Locale.GERMANY
        )
        assertTrue(result is ItemPriceComparison.BestPrice)
        result as ItemPriceComparison.BestPrice
        assertEquals(109L, result.currentPriceMinor)
        assertEquals("1,09 €", result.formattedCurrentPrice)
        assertEquals("REWE", result.currentStoreName)
        assertTrue(result.tiedStoreNames.isEmpty())
        assertEquals("1 l", result.referenceSize)
    }

    @Test
    fun `cheaper elsewhere when other store has lower price`() {
        val itemStores = listOf(
            ItemStore("i1", "s-rewe", ItemStoreMembership.MEMBER, priceMinor = 119L, createdAt = now),
            ItemStore("i1", "s-aldi", ItemStoreMembership.MEMBER, priceMinor = 109L, createdAt = now)
        )
        val result = PriceComparison.compute(
            item = item,
            stores = stores,
            itemStores = itemStores,
            itemStoreGroups = emptyList(),
            storeFilter = StoreFilter.ByStore("s-rewe"),
            currencyCode = "EUR",
            locale = Locale.GERMANY
        )
        assertTrue(result is ItemPriceComparison.CheaperElsewhere)
        result as ItemPriceComparison.CheaperElsewhere
        assertEquals(119L, result.currentPriceMinor)
        assertEquals("Aldi", result.cheapestStoreName)
        assertEquals(109L, result.cheapestPriceMinor)
        assertEquals("1,09 €", result.formattedCheapestPrice)
    }

    @Test
    fun `best price with ties when another store has identical price`() {
        val itemStores = listOf(
            ItemStore("i1", "s-rewe", ItemStoreMembership.MEMBER, priceMinor = 109L, createdAt = now),
            ItemStore("i1", "s-aldi", ItemStoreMembership.MEMBER, priceMinor = 109L, createdAt = now)
        )
        val result = PriceComparison.compute(
            item = item,
            stores = stores,
            itemStores = itemStores,
            itemStoreGroups = emptyList(),
            storeFilter = StoreFilter.ByStore("s-rewe"),
            currencyCode = "EUR",
            locale = Locale.GERMANY
        )
        assertTrue(result is ItemPriceComparison.BestPrice)
        result as ItemPriceComparison.BestPrice
        assertEquals(listOf("Aldi"), result.tiedStoreNames)
    }

    @Test
    fun `unknown price at current store when other store has price`() {
        val itemStores = listOf(
            ItemStore("i1", "s-rewe", ItemStoreMembership.MEMBER, priceMinor = null, createdAt = now),
            ItemStore("i1", "s-aldi", ItemStoreMembership.MEMBER, priceMinor = 109L, createdAt = now)
        )
        val result = PriceComparison.compute(
            item = item,
            stores = stores,
            itemStores = itemStores,
            itemStoreGroups = emptyList(),
            storeFilter = StoreFilter.ByStore("s-rewe"),
            currencyCode = "EUR",
            locale = Locale.GERMANY
        )
        assertTrue(result is ItemPriceComparison.UnknownCurrentPrice)
        result as ItemPriceComparison.UnknownCurrentPrice
        assertEquals("REWE", result.currentStoreName)
        assertEquals("Aldi", result.knownCheapestStoreName)
        assertEquals(109L, result.knownCheapestPriceMinor)
    }

    @Test
    fun `no price at all when neither current nor other stores have prices`() {
        val itemStores = listOf(
            ItemStore("i1", "s-rewe", ItemStoreMembership.MEMBER, priceMinor = null, createdAt = now),
            ItemStore("i1", "s-aldi", ItemStoreMembership.MEMBER, priceMinor = null, createdAt = now)
        )
        val result = PriceComparison.compute(
            item = item,
            stores = stores,
            itemStores = itemStores,
            itemStoreGroups = emptyList(),
            storeFilter = StoreFilter.ByStore("s-rewe"),
            currencyCode = "EUR"
        )
        assertTrue(result is ItemPriceComparison.NoPriceAtAll)
    }

    @Test
    fun `general price info when unfiltered and prices exist`() {
        val itemStores = listOf(
            ItemStore("i1", "s-rewe", ItemStoreMembership.MEMBER, priceMinor = 119L, createdAt = now),
            ItemStore("i1", "s-aldi", ItemStoreMembership.MEMBER, priceMinor = 109L, createdAt = now)
        )
        val result = PriceComparison.compute(
            item = item,
            stores = stores,
            itemStores = itemStores,
            itemStoreGroups = emptyList(),
            storeFilter = StoreFilter.All,
            currencyCode = "EUR",
            locale = Locale.GERMANY
        )
        assertTrue(result is ItemPriceComparison.GeneralPriceInfo)
        result as ItemPriceComparison.GeneralPriceInfo
        assertEquals("Aldi", result.cheapestStoreName)
        assertEquals(109L, result.cheapestPriceMinor)
    }
}
