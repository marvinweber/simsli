# Codebase & Architecture Improvements Plan

This document tracks progress on modularizing oversized files and implementing key architectural enhancements across Simsli.

---

## Progress Overview

- [x] **Phase 1: High-Impact UI Screen Modularization (>1k Lines)**
  - [x] 1.1 `ItemDetailScreen.kt` (1,563 lines → 544 lines)
  - [x] 1.2 `ListScreen.kt` (1,562 lines → 397 lines)
  - [x] 1.3 `StoresScreen.kt` (1,138 lines → 217 lines)
  - [x] 1.4 `SettingsScreen.kt` (1,020 lines → 206 lines)
- [ ] **Phase 2: Secondary Large Screen Modularization (~500–900 Lines)**
  - [x] 2.1 `HouseholdScreen.kt` (904 lines → 223 lines)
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

### 1.1 [`ItemDetailScreen.kt`](file:///Users/marvinweber/dev/simsli/app/src/main/java/net/marvinweber/simsli/ui/screens/item/ItemDetailScreen.kt) (1,563 lines → 544 lines)
Extracted store selection tree, help dialog, 5 CRUD/input dialogs, and reusable form cards.

- [x] **1.1.1 Extract Store Selection Dialogs**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/item/dialogs/StoreSelectionDialog.kt`
  - Move: `StoreSelectionDialog`, `StoreSelectionHelpDialog`, and group tree node rendering.
- [x] **1.1.2 Extract General Item Dialogs**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/item/dialogs/ItemDetailDialogs.kt`
  - Move: `DuplicateItemWarningDialog`, `DiscardChangesDialog`, `DeleteItemDialog`, `CustomUnitDialog`, `AddLinkDialog`.
- [x] **1.1.3 Extract Form Sections & Cards**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/item/components/`
  - Extracted `DetailCard.kt`, `ItemStoresSection.kt`, `ItemDetailsSection.kt`, `ItemNotesSection.kt`.
- [x] **1.1.4 Verification**
  - Verified compilation and unit tests passed.

---

### 1.2 [`ListScreen.kt`](file:///Users/marvinweber/dev/simsli/app/src/main/java/net/marvinweber/simsli/ui/screens/list/ListScreen.kt) (1,562 lines → 397 lines)
Extracted quick-add bottom sheet, filter bar with multi-level dropdowns, swipeable entry rows, and state views.

- [x] **1.2.1 Extract Quick-Add Sheet**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/list/components/ListQuickAddSheet.kt`
  - Moved: `AddItemsSheet`, `AddItemsSearchContent`, `AddItemsSelectedContent`, suggestion rows, `NewItemBadge`.
- [x] **1.2.2 Extract Filter Bar**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/list/components/ListFilterBar.kt`
  - Moved: `ListFilterBar`, `StoreFilterChip`, `CategoryFilterChip`, `FilterMenuChip`, `MenuLeadingIcon`.
- [x] **1.2.3 Extract Entry Rows & Gestures**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/list/components/ListEntryRows.kt`
  - Moved: `ActiveListEntryRow` (swipe gestures, bounce animation, link chips), `RecentlyCheckedRow`.
- [x] **1.2.4 Extract List State Views**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/list/components/ListStateViews.kt`
  - Moved: `LoadingView`, `EmptyListView`, `SearchSuggestionsRow`, `SearchQuickAddChip`.
- [x] **1.2.5 Verification**
  - Ran `:app:testFossDebugUnitTest` (all passed).

---

### 1.3 [`StoresScreen.kt`](file:///Users/marvinweber/dev/simsli/app/src/main/java/net/marvinweber/simsli/ui/screens/stores/StoresScreen.kt) (1,138 lines → 217 lines)
Extracted store category aisle ordering dialog, store/group form dialogs, and draggable store list rows.

- [x] **1.3.1 Extract Store Edit Dialog**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/stores/dialogs/StoreEditDialog.kt`
  - Moved: `StoreEditDialog`, `CheckedCategoryRow`, `UncheckedCategoryRow` (320 lines).
- [x] **1.3.2 Extract Store & Group Form Dialogs**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/stores/dialogs/StoreFormDialogs.kt`
  - Moved: `AddStoreDialog`, `StoreFormDialog`, `GroupDialog`, `DeleteStoreDialog`, `DeleteGroupDialog` (220 lines).
- [x] **1.3.3 Extract Store Rows**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/stores/components/StoreRows.kt`
  - Moved: `StoresList`, `GroupRow`, `StoreRow` (310 lines).
- [x] **1.3.4 Verification**
  - Ran `:app:testFossDebugUnitTest` (all passed).
  - Run `:app:testDebugUnitTest`.
  - Verify store CRUD and category ordering on emulator.

---

### 1.4 [`SettingsScreen.kt`](file:///Users/marvinweber/dev/simsli/app/src/main/java/net/marvinweber/simsli/ui/screens/settings/SettingsScreen.kt) (1,020 lines → 206 lines)
Extracted independent settings cards (Account, Household, About, Developer) and confirmation dialogs.

- [x] **1.4.1 Extract Settings Dialogs**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/settings/dialogs/SettingsDialogs.kt`
  - Moved: `SignOutConfirmDialog`, `SeedDemoConfirmDialog` (70 lines).
- [x] **1.4.2 Extract Settings Section Header & Account Card**
  - Targets: `ui/screens/settings/components/SettingsSectionHeader.kt`, `ui/screens/settings/components/AccountSettingsCard.kt`
  - Moved: `SettingsSectionHeader`, `SignedInAccountCard`, `SignedOutAccountCard` (140 lines).
- [x] **1.4.3 Extract Household & Sync Cards**
  - Target: `app/src/main/java/net/marvinweber/simsli/ui/screens/settings/components/HouseholdSettingsCard.kt`
  - Moved: `HouseholdSettingsCard` (150 lines).
- [x] **1.4.4 Extract About & Developer Cards**
  - Targets: `ui/screens/settings/components/AboutSettingsCard.kt`, `ui/screens/settings/components/DeveloperSettingsCard.kt`
  - Moved: `AboutSettingsCard` (endpoint health, changelog, privacy, guide replay) and `DeveloperSettingsCards` (370 lines + 120 lines).
- [x] **1.4.5 Verification**
  - Ran `:app:testFossDebugUnitTest` (all passed).

---

## Phase 2: Secondary Large Screen Modularization (~500–900 Lines)

- [x] **2.1 [`HouseholdScreen.kt`](file:///Users/marvinweber/dev/simsli/app/src/main/java/net/marvinweber/simsli/ui/screens/household/HouseholdScreen.kt) (904 lines → 223 lines)**
  - Extracted dialogs to `ui/screens/household/dialogs/HouseholdDialogs.kt` (`EditHouseholdDialog`, `InviteDialog`, `FullResyncConfirmDialog`, `JoinWarningDialog`, `JoinHouseholdDialog`).
  - Extracted cards to `ui/screens/household/components/` (`HouseholdOverviewCard.kt`, `HouseholdMaintenanceCard.kt`, `HouseholdSwitchCard.kt`).
  - Ran unit tests (all passed).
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

