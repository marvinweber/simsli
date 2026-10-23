# Codebase & Architecture Improvements Plan

This document tracks progress on modularizing oversized files and implementing key architectural enhancements across Simsli.

---

## Progress Overview

- [ ] **Phase 1: High-Impact UI Screen Modularization (>1k Lines)**
  - [ ] 1.1 `ItemDetailScreen.kt` (1,563 lines → ~350 lines)
  - [ ] 1.2 `ListScreen.kt` (1,562 lines → ~400 lines)
  - [ ] 1.3 `StoresScreen.kt` (1,138 lines → ~450 lines)
  - [ ] 1.4 `SettingsScreen.kt` (1,020 lines → ~200 lines)
- [ ] **Phase 2: Secondary Large Screen Modularization (~500–900 Lines)**
  - [ ] 2.1 `HouseholdScreen.kt` (904 lines → ~350 lines)
  - [ ] 2.2 `OnboardingScreen.kt` (622 lines → ~300 lines)
  - [ ] 2.3 `SignInScreen.kt` (547 lines → ~250 lines)
  - [ ] 2.4 `CategoriesScreen.kt` (502 lines → ~300 lines)
- [ ] **Phase 3: Domain Layer & Use Case Introductions**
  - [ ] 3.1 Shopping List Use Cases (decouple `ListViewModel` from 8 repositories)
  - [ ] 3.2 Catalog Item Use Cases (decouple `ItemDetailViewModel`)
  - [ ] 3.3 Household & Sync Use Cases (decouple `SettingsViewModel`)
- [ ] **Phase 4: Sync Pipeline Decomposition (`SyncManager.kt`)**
  - [ ] 4.1 Extract Outbox Pusher (`OutboxPusher`)
  - [ ] 4.2 Extract Delta Puller (`DeltaPuller`)
  - [ ] 4.3 Extract Garbage Collection Worker (`EntryGarbageCollector`)
- [ ] **Phase 5: Intensive End-to-End Verification & Merge**
  - [ ] 5.1 Full Unit & Architecture Test Suite (`testFossDebugUnitTest`, `testPlayDebugUnitTest`)
  - [ ] 5.2 Device/Emulator Smoke Test: Shopping List operations (add, check off, filter by store/category, search, fast-add sheet)
  - [ ] 5.3 Device/Emulator Smoke Test: Catalog item CRUD & store/group selection tree
  - [ ] 5.4 Device/Emulator Smoke Test: Stores & Categories management (create, reorder, group hierarchy)
  - [ ] 5.5 Device/Emulator Smoke Test: Settings & Account flows (sync trigger, statistics, demo seed)
  - [ ] 5.6 Wear OS companion compatibility check
  - [ ] 5.7 Final review & merge to `main`

---

## Phase 1: High-Impact UI Screen Modularization (>1k Lines)

### 1.1 [`ItemDetailScreen.kt`](file:///Users/marvinweber/dev/simsli/app/src/main/java/net/marvinweber/simsli/ui/screens/item/ItemDetailScreen.kt) (1,563 lines)
Currently inlines the full store group tree dialog, help dialog, 4 confirmation dialogs, and all form sections.

- [ ] **1.1.1 Extract Store Selection Dialogs**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/item/dialogs/StoreSelectionDialog.kt`
  - Move: `StoreSelectionDialog`, `StoreSelectionHelpDialog`, and group tree node rendering (~370 lines).
- [ ] **1.1.2 Extract General Item Dialogs**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/item/dialogs/ItemDetailDialogs.kt`
  - Move: `DuplicateItemWarningDialog`, `DiscardChangesDialog`, `DeleteItemDialog` (~150 lines).
- [ ] **1.1.3 Extract Form Sections**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/item/components/`
  - Extract `ItemStoresSection.kt` (assigned store chips, group badge summaries, (+) edit trigger).
  - Extract `ItemDetailsSection.kt` (category picker dropdown, unit selection chips/menu).
  - Extract `ItemNotesSection.kt` (notes input + link preview chips + link dialog trigger).
- [ ] **1.1.4 Verification**
  - Run `:app:testDebugUnitTest`.
  - Assemble and verify item create & edit flows on emulator.

---

### 1.2 [`ListScreen.kt`](file:///Users/marvinweber/dev/simsli/app/src/main/java/net/marvinweber/simsli/ui/screens/list/ListScreen.kt) (1,562 lines)
The main shopping list screen contains the entire quick-add bottom sheet, filter bar with multi-level dropdowns, and complex swipeable entry rows with animations.

- [ ] **1.2.1 Extract Quick-Add Sheet**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/list/components/ListQuickAddSheet.kt`
  - Move: `AddItemsSheet`, `AddItemsSearchContent`, `AddItemsSelectedContent`, suggestion rows, `NewItemBadge` (~340 lines).
- [ ] **1.2.2 Extract Filter Bar**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/list/components/ListFilterBar.kt`
  - Move: `ListFilterBar`, `StoreFilterChip`, `CategoryFilterChip`, `FilterMenuChip`, `MenuLeadingIcon` (~375 lines).
- [ ] **1.2.3 Extract Entry Rows & Gestures**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/list/components/ListEntryRows.kt`
  - Move: `ActiveListEntryRow` (swipe gestures, bounce animation, link chips), `RecentlyCheckedRow` (~260 lines).
- [ ] **1.2.4 Extract List State Views**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/list/components/ListStateViews.kt`
  - Move: `LoadingView`, `EmptyListView`, `SearchSuggestionsRow`, `SearchQuickAddChip` (~100 lines).
- [ ] **1.2.5 Verification**
  - Run `:app:testDebugUnitTest`.
  - Verify list gestures, filter chips, search, and fast-add on emulator.

---

### 1.3 [`StoresScreen.kt`](file:///Users/marvinweber/dev/simsli/app/src/main/java/net/marvinweber/simsli/ui/screens/stores/StoresScreen.kt) (1,138 lines)
Over 50% of this file (~570 lines) consists of dialogs, notably the custom category drag-and-drop reordering dialog.

- [ ] **1.3.1 Extract Store Edit Dialog**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/stores/dialogs/StoreEditDialog.kt`
  - Move: `StoreEditDialog`, `CheckedCategoryRow`, `UncheckedCategoryRow` (~320 lines).
- [ ] **1.3.2 Extract Store & Group Form Dialogs**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/stores/dialogs/StoreFormDialogs.kt`
  - Move: `AddStoreDialog`, `StoreFormDialog`, `GroupDialog`, `DeleteStoreDialog`, `DeleteGroupDialog` (~250 lines).
- [ ] **1.3.3 Extract Store Rows**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/stores/components/StoreRows.kt`
  - Move: `StoresList`, `GroupRow`, `StoreRow` (~220 lines).
- [ ] **1.3.4 Verification**
  - Run `:app:testDebugUnitTest`.
  - Verify store CRUD and category ordering on emulator.

---

### 1.4 [`SettingsScreen.kt`](file:///Users/marvinweber/dev/simsli/app/src/main/java/net/marvinweber/simsli/ui/screens/settings/SettingsScreen.kt) (1,020 lines)
A single monolithic 900-line composable combining all settings modules and dialogs.

- [ ] **1.4.1 Extract Settings Cards**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/settings/components/`
  - Extract `AccountSettingsCard.kt` (auth, sign in / switch account, user info).
  - Extract `HouseholdSettingsCard.kt` (summary card, member avatars, navigation to Household screen).
  - Extract `SyncSettingsCard.kt` (status indicator, relative sync time, manual sync action).
  - Extract `StatisticsTeaserCard.kt` (preview card leading to statistics screen).
  - Extract `DebugSettingsCard.kt` (developer options, seed demo data, database inspection).
  - Extract `AboutSettingsCard.kt` (version, licenses, privacy policy, legal links).
- [ ] **1.4.2 Extract Settings Dialogs**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/settings/dialogs/SettingsDialogs.kt`
  - Move: Sign-out confirmation, account deletion, demo seed confirmation (~120 lines).
- [ ] **1.4.3 Verification**
  - Run `:app:testDebugUnitTest`.
  - Verify all settings sections and debug actions on emulator.

---

## Phase 2: Secondary Large Screen Modularization (~500–900 Lines)

- [ ] **2.1 [`HouseholdScreen.kt`](file:///Users/marvinweber/dev/simsli/app/src/main/java/net/marvinweber/simsli/ui/screens/household/HouseholdScreen.kt) (904 lines)**
  - Extract invite code generator and QR dialogs to `HouseholdInviteDialogs.kt`.
  - Extract emoji selector sheet to `HouseholdEmojiSheet.kt`.
  - Extract member list section to `HouseholdMembersSection.kt`.
- [ ] **2.2 [`OnboardingScreen.kt`](file:///Users/marvinweber/dev/simsli/app/src/main/java/net/marvinweber/simsli/ui/screens/onboarding/OnboardingScreen.kt) (622 lines)**
  - Decompose multi-step carousel screens into dedicated step composables.
- [ ] **2.3 [`SignInScreen.kt`](file:///Users/marvinweber/dev/simsli/app/src/main/java/net/marvinweber/simsli/ui/screens/signin/SignInScreen.kt) (547 lines)**
  - Separate magic link flow and password flow into sub-composables.
- [ ] **2.4 [`CategoriesScreen.kt`](file:///Users/marvinweber/dev/simsli/app/src/main/java/net/marvinweber/simsli/ui/screens/categories/CategoriesScreen.kt) (502 lines)**
  - Extract category dialogs and drag-and-drop category rows into separate components.

---

## Phase 3: Domain Layer & Use Case Introductions

*Convention in `AGENTS.md`: "No business logic in Composables or ViewModels — use UseCases".*

Currently, ViewModels inject up to 8 repositories directly and handle complex cross-table business logic inline.

- [ ] **3.1 Shopping List Use Cases**
  - `ToggleListEntryDoneUseCase` (toggles done, records monthly stats, marks seen, schedules sync).
  - `FastAddEntryUseCase` (validates catalog presence, creates one-time or permanent item, creates entry).
  - `ReorderCategoriesUseCase` (gap-based recalculation without full re-indexing).
- [ ] **3.2 Catalog Item Use Cases**
  - `SaveCatalogItemUseCase` (duplicate/similarity checks, stores reconciliation, price edits, optional list addition).
  - `DeleteCatalogItemUseCase` (cascades entry deletion, store link deletion, soft deletes).
- [ ] **3.3 Household & Sync Use Cases**
  - `AdoptHouseholdUseCase` (first sync offline adoption RPC call).
  - `JoinHouseholdUseCase` (invite token validation, old household cleanup, adopt new).

---

## Phase 4: Sync Pipeline Decomposition ([`SyncManager.kt`](file:///Users/marvinweber/dev/simsli/app/src/main/java/net/marvinweber/simsli/data/sync/SyncManager.kt) - 827 lines)

Currently, `SyncManager` handles multiple distinct responsibilities in a single class.

- [ ] **4.1 Extract Outbox Pusher (`OutboxPusher`)**
  - Topological entity dependency sorting (`HOUSEHOLD` → `STORE_GROUP` → `STORE` → `CATEGORY` → `ITEM` → `LIST_ENTRY`).
  - Outbox row fetching and batch execution with exponential backoff.
- [ ] **4.2 Extract Delta Puller (`DeltaPuller`)**
  - Watermark-based delta pulls for updated entities.
  - Full-reconciliation engine for `item_stores` and `item_store_groups`.
- [ ] **4.3 Extract Garbage Collector (`EntryGarbageCollector`)**
  - Deterministic 24-hour TTL deletion of checked-off entries and temporary `ONE_TIME` catalog items.

---

## Phase 5: Intensive End-to-End Verification & Merge

All code improvements are accumulated on the branch and verified systematically before merging back to `main`.

- [ ] **5.1 Automated Test Suites**
  - Execute full unit test suites across all flavors:
    `JAVA_HOME=... ./gradlew :app:testFossDebugUnitTest :app:testPlayDebugUnitTest`
  - Build release and debug artifacts:
    `./gradlew :app:assembleDebug :wear:assembleDebug`
- [ ] **5.2 Shopping List Verification (Emulator UI)**
  - Fast-add sheet: prefix matching, new item creation, custom units, default units.
  - Active entries: store filter chip narrowing, category grouping, check-off gestures, undo snackbar.
  - Recently checked: TTL display, clear done action, re-adding to active list.
- [ ] **5.3 Catalog Verification (Emulator UI)**
  - Items tab: category headers, search fold, note & link indicators, add to list sheet.
  - Item detail screen: name, category dropdown, default unit chip selector, note & interactive link chips.
  - Store selection dialog: store group tree expansion, single store exclusion, favorite star toggle.
  - Two buttons on create: "Add" (catalog only) vs "Add to catalog & list" (immediate entry creation).
- [ ] **5.4 Stores & Categories Verification (Emulator UI)**
  - Stores tab: store group creation, store creation/edit, category custom drag ordering.
  - Categories tab: category creation, emoji selection, deletion.
- [ ] **5.5 Settings & Sync Verification (Emulator UI & Backend)**
  - Settings screen: account card, household summary, statistics card, dev/debug demo seeding.
  - Sync roundtrip: local change flush, watermark delta pull, Supabase db reflection.
- [ ] **5.6 Wear OS Smoke Check**
  - Build and install Wear OS app on `emulator-5556`.
  - Verify tile and shopping list companion sync.
- [ ] **5.7 Branch Merge**
  - Clean git status, no uncommitted changes, signed squash or merge commit into `main`.

