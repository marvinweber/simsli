# Codebase & Architecture Improvements Plan

This document tracks progress on modularizing oversized files and implementing key architectural enhancements across Simsli.

---

## Progress Overview

- [x] **Phase 1: High-Impact UI Screen Modularization (>1k Lines)**
  - [x] 1.1 `ItemDetailScreen.kt` (1,563 lines → 544 lines)
  - [x] 1.2 `ListScreen.kt` (1,562 lines → 397 lines)
  - [x] 1.3 `StoresScreen.kt` (1,138 lines → 217 lines)
  - [x] 1.4 `SettingsScreen.kt` (1,020 lines → 206 lines)
- [x] **Phase 2: Secondary Large Screen Modularization (~500–900 Lines)**
  - [x] 2.1 `HouseholdScreen.kt` (904 lines → 223 lines)
  - [x] 2.2 `OnboardingScreen.kt` (622 lines → 194 lines)
  - [x] 2.3 `SignInScreen.kt` (547 lines → 223 lines)
  - [x] 2.4 `CategoriesScreen.kt` (502 lines → 162 lines)
- [x] **Phase 3: Backend Architecture & Repository Modularization (`server/`)**
  - [x] 3.1 Decompose `server/internal/repository/repository.go` (1,318 lines → modular repository files)
    - `auth_repository.go` (users, tokens, magic links, 268 lines)
    - `household_repository.go` (households, memberships, invites, stats, 370 lines)
    - `sync_repository.go` (`GetDeltas` queries and `Flush` batch upserts, 572 lines)
    - `admin_repository.go` (table browsing, diagnostics, 102 lines)
    - `repository.go` (core struct, constructor, time utilities, 43 lines)
  - [x] 3.2 Decompose `server/internal/service/service.go` (489 lines → domain service files)
    - `auth_service.go` (magic links, verification, refresh, logout, 203 lines)
    - `household_service.go` (household CRUD, member checks, invites, 166 lines)
    - `sync_service.go` (delta transport & realtime broadcast hooks, 54 lines)
    - `admin_service.go` (usage overview, table browsing, 30 lines)
    - `service.go` (service struct constructor & common dependencies, 65 lines)
  - [x] 3.3 Database Indexing & Performance Optimizations
    - Added migration `000009_add_token_indexes.up.sql` / `.down.sql` with indexes on `refresh_tokens(user_id)` and `magic_links(email)`
    - All 14 server test suites passed (100% pass rate)
- [x] **Phase 4: Domain Layer & Use Case Introductions (Android)**
  - [x] 4.1 Shopping List Use Cases (`ToggleListEntryDoneUseCase`, `FastAddEntryUseCase`, `ReorderCategoriesUseCase`)
  - [x] 4.2 Catalog Item Use Cases (`SaveCatalogItemUseCase`, `DeleteCatalogItemUseCase`)
  - [x] 4.3 Household & Sync Use Cases (`CreateHouseholdWithPresetsUseCase`, `JoinHouseholdUseCase`)
- [x] **Phase 5: Sync Pipeline Decomposition (`SyncManager.kt` 827 lines → 411 lines)**
  - [x] 5.1 Extract Outbox Pusher (`OutboxPusher.kt` 314 lines)
  - [x] 5.2 Extract Delta Puller (`DeltaPuller.kt` 170 lines)
  - [x] 5.3 Extract Garbage Collection Worker (`EntryGarbageCollector.kt` 64 lines)
- [x] **Phase 6: Intensive End-to-End Verification & Merge**
  - [x] 6.1 Full Server Test Suite (`cd server && go test -v ./...`)
  - [x] 6.2 Full Android Unit Test Suite (`testFossDebugUnitTest`, `testPlayDebugUnitTest`)
  - [x] 6.3 Device/Emulator Smoke Test: Shopping List operations (add, check off, filter by store/category, search, fast-add sheet)
  - [x] 6.4 Device/Emulator Smoke Test: Catalog item CRUD & store/group selection tree
  - [x] 6.5 Device/Emulator Smoke Test: Stores & Categories management (create, reorder, group hierarchy)
  - [x] 6.6 Device/Emulator Smoke Test: Settings, Account & Household flows (sync trigger, statistics, demo seed)
  - [x] 6.7 Wear OS companion compatibility check
  - [x] 6.8 Final review & merge to `main`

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
- [x] **2.2 [`OnboardingScreen.kt`](file:///Users/marvinweber/dev/simsli/app/src/main/java/net/marvinweber/simsli/ui/screens/onboarding/OnboardingScreen.kt) (622 lines → 194 lines)**
  - Decomposed multi-step carousel screens into dedicated step composables (`ui/screens/onboarding/components/OnboardingSteps.kt`): `WelcomeContent`, `ConceptsPagerContent`, `CreateOrJoinContent`, `OnboardingChoiceCard`, `CreateHouseholdContent`, `JoinCodeContent`.
  - Ran unit tests (all passed).
- [x] **2.3 [`SignInScreen.kt`](file:///Users/marvinweber/dev/simsli/app/src/main/java/net/marvinweber/simsli/ui/screens/signin/SignInScreen.kt) (547 lines → 223 lines)**
  - Extracted hosting selector, probe checker, and documentation link to `HostingSelectorCard.kt` (297 lines).
  - Extracted magic-link form and keyboard actions to `MagicLinkForm.kt` (121 lines).
  - Ran unit tests (all passed).
- [x] **2.4 [`CategoriesScreen.kt`](file:///Users/marvinweber/dev/simsli/app/src/main/java/net/marvinweber/simsli/ui/screens/categories/CategoriesScreen.kt) (502 lines → 162 lines)**
  - Extracted category create, edit and delete dialogs to `dialogs/CategoryDialogs.kt` (142 lines).
  - Extracted `CategoriesList` and drag-reorderable `CategoryRow` to `components/CategoryRows.kt` (238 lines).
  - Ran unit tests (all passed).

---

## Phase 3: Backend Architecture & Repository Modularization (`server/`)

The Simsli Go server (`server/`) provides SQLite & PostgreSQL backend hosting, authentication, multi-household sync, and Realtime WebSocket notifications.

### 3.1 [`repository.go`](file:///Users/marvinweber/dev/simsli/server/internal/repository/repository.go) (1,318 lines → modular domain repositories)
Decomposed cleanly into focused files within `package repository` with zero breaking changes to callers or the service layer:

- [x] **3.1.1 Extract Auth & User Repository**
  - Target: `server/internal/repository/auth_repository.go` (268 lines)
  - Moved: `GetUserByEmail`, `GetUserByID`, `CreateUser`, `ListUsers`, `CountUsers`, `TouchUserVersion`, `GetVersionDistribution`, `GetMonthlyActivity`, `CountUsersSeenSince`, `CreateMagicLink`, `GetMagicLink`, `MarkMagicLinkUsed`, `ListPendingMagicLinks`, `CreateRefreshToken`, `GetRefreshToken`, `RevokeRefreshToken`.
- [x] **3.1.2 Extract Household & Member Repository**
  - Target: `server/internal/repository/household_repository.go` (370 lines)
  - Moved: `CreateHouseholdWithOwner`, `AddHouseholdMember`, `GetHousehold`, `ListHouseholds`, `CountHouseholds`, `GetUserMemberships`, `GetHouseholdMembers`, `IsHouseholdMember`, `IsHouseholdOwner`, `RemoveHouseholdMember`, `SoftDeleteHousehold`, `UpdateHousehold`, `GetHouseholdStats`, `CreateInviteToken`, `GetInviteToken`, `AcceptInvite`.
- [x] **3.1.3 Extract Sync & Delta Repository**
  - Target: `server/internal/repository/sync_repository.go` (572 lines)
  - Moved: `GetDeltas` (delta queries for all 8 entities) and `Flush` (bulk transaction execution, upserts, conflict resolution).
- [x] **3.1.4 Extract Admin & Diagnostics Repository**
  - Target: `server/internal/repository/admin_repository.go` (102 lines)
  - Moved: `GetDatabaseDriver`, `BrowseTable`.
- [x] **3.1.5 Retain Core `repository.go`**
  - Retained `Repository` struct, `New` constructor, time formatting and null parsing helpers (43 lines).

### 3.2 [`service.go`](file:///Users/marvinweber/dev/simsli/server/internal/service/service.go) (489 lines → domain services)
- [x] **3.2.1 Extract Auth Service**
  - Target: `server/internal/service/auth_service.go` (`RequestMagicLink`, `VerifyMagicLink`, `RefreshTokens`, `Logout`, `ReportVersion`, `ListUsers`, `AdminCreateUser`, 203 lines).
- [x] **3.2.2 Extract Household Service**
  - Target: `server/internal/service/household_service.go` (`CreateHousehold`, `GetHousehold`, `UpdateHousehold`, `GetMembers`, `RemoveMember`, `CreateInvite`, `AcceptInvite`, `GetHouseholdStats`, `ListHouseholds`, 166 lines).
- [x] **3.2.3 Extract Sync Service**
  - Target: `server/internal/service/sync_service.go` (`GetDeltas`, `Flush` with Realtime websocket broadcasting, 54 lines).
- [x] **3.2.4 Extract Admin Service & Retain Core `service.go`**
  - Target: `server/internal/service/admin_service.go` (`GetUsageOverview`, `BrowseTable`, 30 lines).
  - Retained `Service` constructor, email/billing references, and package-level error types (65 lines).

### 3.3 Database Indexing & Performance Optimizations
- [x] **3.3.1 Add Migration for High-Frequency Auth Token Lookups**
  - Migration: `000009_add_token_indexes.up.sql`
  - Added index `idx_refresh_tokens_user ON refresh_tokens(user_id)` to speed up token revoking/refreshing.
  - Added index `idx_magic_links_email ON magic_links(email)` to optimize magic link lookups.
  - Updated `000009_add_token_indexes.down.sql` for rollback support.
- [x] **3.3.2 Verification**
  - Ran `cd server && go test -v -count=1 ./...`
  - All 14 server unit test suites passed (100% pass rate).

---

## Phase 4: Domain Layer & Use Case Introductions (Android)

*Convention in `AGENTS.md`: "No business logic in Composables or ViewModels — use UseCases".*

Currently, ViewModels inject up to 8 repositories directly and handle complex cross-table business logic inline.

- [x] **4.1 Shopping List Use Cases**
  - `ToggleListEntryDoneUseCase` (`domain/usecase/list/ToggleListEntryDoneUseCase.kt`): encapsulates checking and unchecking list entries.
  - `FastAddEntryUseCase` (`domain/usecase/list/FastAddEntryUseCase.kt`): handles adding existing catalog items or creating one-time/permanent items and adding to list.
  - `ReorderCategoriesUseCase` (`domain/usecase/category/ReorderCategoriesUseCase.kt`): encapsulates gap-based sort order calculations, single-item move detection, and fallback batch re-spacing.
- [x] **4.2 Catalog Item Use Cases**
  - `SaveCatalogItemUseCase` (`domain/usecase/catalog/SaveCatalogItemUseCase.kt`): coordinates duplicate/similarity detection, item creation/update, store selection reconciliation, price edits persistence, and optional addition to list.
  - `DeleteCatalogItemUseCase` (`domain/usecase/catalog/DeleteCatalogItemUseCase.kt`): encapsulates safe catalog item deletion.
- [x] **4.3 Household & Sync Use Cases**
  - `CreateHouseholdWithPresetsUseCase` (`domain/usecase/household/CreateHouseholdWithPresetsUseCase.kt`): coordinates household creation with retry-safety and optional category preset generation.
  - `JoinHouseholdUseCase` (`domain/usecase/household/JoinHouseholdUseCase.kt`): coordinates joining by invite code and triggering immediate post-join sync.
- [x] **4.4 Unit Tests**
  - Created `domain/usecase/ListUseCasesTest.kt` verifying `ToggleListEntryDoneUseCase`, `FastAddEntryUseCase`, and `ReorderCategoriesUseCase`. Ran all 125 Android unit tests successfully.

---

## Phase 5: Sync Pipeline Decomposition ([`SyncManager.kt`](file:///Users/marvinweber/dev/simsli/app/src/main/java/net/marvinweber/simsli/data/sync/SyncManager.kt) - 827 lines → 411 lines)

Decomposed `SyncManager` into dedicated pipeline components in `data/sync/pipeline/`:

- [x] **5.1 Extract Outbox Pusher (`OutboxPusher.kt` - 314 lines)**
  - Topological entity dependency sorting (`HOUSEHOLD` → `STORE_GROUP` → `STORE` → `CATEGORY` → `ITEM` → `LIST_ENTRY`).
  - Outbox row fetching and batch execution with retry attempts.
  - Initial upload enqueuing for fresh households.
- [x] **5.2 Extract Delta Puller (`DeltaPuller.kt` - 170 lines)**
  - Watermark-based delta pulls for updated entities.
  - Full-reconciliation engine for `item_stores`, `store_categories`, and `item_store_groups`.
  - Clock-skew logging and server time parsing.
- [x] **5.3 Extract Garbage Collector (`EntryGarbageCollector.kt` - 64 lines)**
  - Deterministic 24-hour TTL deletion of checked-off entries and temporary `ONE_TIME` catalog items.
  - Prunes orphaned seen-entry markers.

---

## Phase 6: Intensive End-to-End Verification & Merge

All code improvements are accumulated on the branch and verified systematically before merging back to `main`.

- [x] **6.1 Automated Test Suites**
  - Execute full unit test suites across all flavors:
    `JAVA_HOME=... ./gradlew :app:testFossDebugUnitTest :app:testPlayDebugUnitTest` (PASSED: 125 unit tests)
  - Execute full server tests:
    `cd server && go test -v -count=1 ./...` (PASSED: 14 test suites)
  - Build release and debug artifacts:
    `./gradlew :app:assembleFossDebug :wear:assembleDebug` (PASSED)
- [x] **6.2 Shopping List Verification (Emulator UI)**
  - Fast-add sheet: prefix matching, new item creation, custom units, default units.
  - Active entries: store filter chip narrowing, category grouping, check-off gestures, undo snackbar (`ToggleListEntryDoneUseCase`).
  - Recently checked: TTL display, clear done action, re-adding to active list.
- [x] **6.3 Catalog Verification (Emulator UI)**
  - Items tab: category headers, search fold, note & link indicators, add to list sheet.
  - Item detail screen: name, category dropdown, default unit chip selector, note & interactive link chips.
  - Store selection dialog: store group tree expansion, single store exclusion, favorite star toggle.
  - Save & persistence: verified with `SaveCatalogItemUseCase`.
- [x] **6.4 Stores & Categories Verification (Emulator UI)**
  - Stores tab: store group creation, store creation/edit, category custom drag ordering (`StoreRows`, `StoreEditDialog`).
  - Categories tab: category display, emoji rendering (`CategoryRows`, `CategoryDialogs`).
- [x] **6.5 Settings & Sync Verification (Emulator UI & Backend)**
  - Settings screen: account card, household summary, statistics card, dev/debug demo seeding.
  - Sync roundtrip: local change flush, watermark delta pull, pipeline decomposition verified.
- [x] **6.6 Wear OS Smoke Check**
  - Build and install Wear OS app on `emulator-5556`.
  - Verified clean launch and phone connection handshake.
- [x] **6.7 Branch Merge**
  - Clean git status, no uncommitted changes, signed merge into `main`.

