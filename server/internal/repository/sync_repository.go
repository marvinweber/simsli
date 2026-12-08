package repository

import (
	"context"
	"database/sql"
	"encoding/json"
	"errors"
	"fmt"
	"strings"
	"time"

	"net.marvinweber.simsli/server/internal/model"
)

// --- Delta Sync ---

func (r *Repository) GetDeltas(ctx context.Context, householdID string, since time.Time) (*model.DeltaResponse, error) {
	tx, err := r.db.BeginTx(ctx, &sql.TxOptions{ReadOnly: true})
	if err != nil {
		return nil, fmt.Errorf("begin get deltas tx: %w", err)
	}
	defer tx.Rollback()

	sinceStr := formatTime(since)
	resp := &model.DeltaResponse{
		ActiveEntryIDs: []string{},
		ServerTime:     time.Now().UTC(),
	}

	// Household (if updated since)
	var hh model.Household
	var hhCa, hhUa string
	var hhDa, hhIcon, hhCurrency sql.NullString
	if err := tx.QueryRowContext(ctx,
		"SELECT id, name, icon, currency, created_at, updated_at, deleted_at FROM households WHERE id = ? AND updated_at > ?",
		householdID, sinceStr,
	).Scan(&hh.ID, &hh.Name, &hhIcon, &hhCurrency, &hhCa, &hhUa, &hhDa); err == nil {
		hh.CreatedAt, _ = parseTime(hhCa)
		hh.UpdatedAt, _ = parseTime(hhUa)
		hh.DeletedAt = parseNullTime(hhDa)
		if hhIcon.Valid && hhIcon.String != "" {
			hh.Icon = &hhIcon.String
		}
		if hhCurrency.Valid && hhCurrency.String != "" {
			hh.Currency = &hhCurrency.String
		} else {
			hh.Currency = &defaultCurrency
		}
		resp.Household = &hh
	}

	// Store groups
	sgRows, err := tx.QueryContext(ctx,
		"SELECT id, household_id, name, sort_order, created_at, updated_at, deleted_at FROM store_groups WHERE household_id = ? AND updated_at > ?",
		householdID, sinceStr,
	)
	if err != nil {
		return nil, fmt.Errorf("query store_groups: %w", err)
	}
	defer sgRows.Close()
	for sgRows.Next() {
		var sg model.StoreGroup
		var ca, ua string
		var da sql.NullString
		if err := sgRows.Scan(&sg.ID, &sg.HouseholdID, &sg.Name, &sg.SortOrder, &ca, &ua, &da); err != nil {
			return nil, err
		}
		sg.CreatedAt, _ = parseTime(ca)
		sg.UpdatedAt, _ = parseTime(ua)
		sg.DeletedAt = parseNullTime(da)
		resp.StoreGroups = append(resp.StoreGroups, sg)
	}

	// Stores
	storeRows, err := tx.QueryContext(ctx,
		"SELECT id, household_id, name, sort_order, group_id, created_at, updated_at, deleted_at FROM stores WHERE household_id = ? AND updated_at > ?",
		householdID, sinceStr,
	)
	if err != nil {
		return nil, fmt.Errorf("query stores: %w", err)
	}
	defer storeRows.Close()
	for storeRows.Next() {
		var s model.Store
		var ca, ua string
		var da, groupID sql.NullString
		if err := storeRows.Scan(&s.ID, &s.HouseholdID, &s.Name, &s.SortOrder, &groupID, &ca, &ua, &da); err != nil {
			return nil, err
		}
		if groupID.Valid {
			s.GroupID = &groupID.String
		}
		s.CreatedAt, _ = parseTime(ca)
		s.UpdatedAt, _ = parseTime(ua)
		s.DeletedAt = parseNullTime(da)
		resp.Stores = append(resp.Stores, s)
	}

	// Categories
	catRows, err := tx.QueryContext(ctx,
		"SELECT id, household_id, name, emoji, sort_order, created_at, updated_at, deleted_at FROM categories WHERE household_id = ? AND updated_at > ?",
		householdID, sinceStr,
	)
	if err != nil {
		return nil, fmt.Errorf("query categories: %w", err)
	}
	defer catRows.Close()
	for catRows.Next() {
		var c model.Category
		var ca, ua string
		var da sql.NullString
		if err := catRows.Scan(&c.ID, &c.HouseholdID, &c.Name, &c.Emoji, &c.SortOrder, &ca, &ua, &da); err != nil {
			return nil, err
		}
		c.CreatedAt, _ = parseTime(ca)
		c.UpdatedAt, _ = parseTime(ua)
		c.DeletedAt = parseNullTime(da)
		resp.Categories = append(resp.Categories, c)
	}

	// Items
	itemRows, err := tx.QueryContext(ctx,
		"SELECT id, household_id, category_id, name, notes, type, default_unit, reference_size, sort_order, links, created_at, updated_at, deleted_at FROM items WHERE household_id = ? AND updated_at > ?",
		householdID, sinceStr,
	)
	if err != nil {
		return nil, fmt.Errorf("query items: %w", err)
	}
	defer itemRows.Close()
	for itemRows.Next() {
		var i model.Item
		var catID, du, rs, da, linksStr sql.NullString
		var ca, ua string
		if err := itemRows.Scan(&i.ID, &i.HouseholdID, &catID, &i.Name, &i.Notes, &i.Type, &du, &rs, &i.SortOrder, &linksStr, &ca, &ua, &da); err != nil {
			return nil, err
		}
		if catID.Valid {
			i.CategoryID = &catID.String
		}
		if du.Valid {
			i.DefaultUnit = &du.String
		}
		if rs.Valid {
			i.ReferenceSize = &rs.String
		}
		if linksStr.Valid && linksStr.String != "" {
			_ = json.Unmarshal([]byte(linksStr.String), &i.Links)
		}
		if i.Links == nil {
			i.Links = []model.ItemLink{}
		}
		i.CreatedAt, _ = parseTime(ca)
		i.UpdatedAt, _ = parseTime(ua)
		i.DeletedAt = parseNullTime(da)
		resp.Items = append(resp.Items, i)
	}

	// List entries
	entryRows, err := tx.QueryContext(ctx,
		"SELECT id, household_id, item_id, quantity, unit, comment, done, completed_at, created_by, created_at, updated_at FROM list_entries WHERE household_id = ? AND updated_at > ?",
		householdID, sinceStr,
	)
	if err != nil {
		return nil, fmt.Errorf("query list_entries: %w", err)
	}
	defer entryRows.Close()
	for entryRows.Next() {
		var le model.ListEntry
		var q sql.NullFloat64
		var u, comm, cb, compAt sql.NullString
		var doneInt int
		var ca, ua string
		if err := entryRows.Scan(&le.ID, &le.HouseholdID, &le.ItemID, &q, &u, &comm, &doneInt, &compAt, &cb, &ca, &ua); err != nil {
			return nil, err
		}
		if q.Valid {
			le.Quantity = &q.Float64
		}
		if u.Valid {
			le.Unit = &u.String
		}
		if comm.Valid {
			le.Comment = &comm.String
		}
		if cb.Valid {
			le.CreatedBy = &cb.String
		}
		le.Done = doneInt == 1
		le.CompletedAt = parseNullTime(compAt)
		le.CreatedAt, _ = parseTime(ca)
		le.UpdatedAt, _ = parseTime(ua)
		resp.ListEntries = append(resp.ListEntries, le)
	}

	// Active list entry IDs (for hard-delete reconciliation on clients)
	entryIDRows, err := tx.QueryContext(ctx,
		"SELECT id FROM list_entries WHERE household_id = ?",
		householdID,
	)
	if err != nil {
		return nil, fmt.Errorf("query active list_entry ids: %w", err)
	}
	defer entryIDRows.Close()
	for entryIDRows.Next() {
		var id string
		if err := entryIDRows.Scan(&id); err != nil {
			return nil, err
		}
		resp.ActiveEntryIDs = append(resp.ActiveEntryIDs, id)
	}

	// Full-reconcile tables (item_stores, store_categories, item_store_groups)
	isRows, err := tx.QueryContext(ctx,
		"SELECT item_id, store_id, membership, favorite, price_minor, created_at FROM item_stores WHERE item_id IN (SELECT id FROM items WHERE household_id = ?)",
		householdID,
	)
	if err != nil {
		return nil, fmt.Errorf("query item_stores: %w", err)
	}
	defer isRows.Close()
	for isRows.Next() {
		var is model.ItemStore
		var price sql.NullInt64
		var ca string
		if err := isRows.Scan(&is.ItemID, &is.StoreID, &is.Membership, &is.Favorite, &price, &ca); err != nil {
			return nil, err
		}
		if price.Valid {
			is.Price = &price.Int64
		}
		is.CreatedAt, _ = parseTime(ca)
		resp.ItemStores = append(resp.ItemStores, is)
	}

	scRows, err := tx.QueryContext(ctx,
		"SELECT store_id, category_id, sort_order FROM store_categories WHERE store_id IN (SELECT id FROM stores WHERE household_id = ?)",
		householdID,
	)
	if err != nil {
		return nil, fmt.Errorf("query store_categories: %w", err)
	}
	defer scRows.Close()
	for scRows.Next() {
		var sc model.StoreCategory
		if err := scRows.Scan(&sc.StoreID, &sc.CategoryID, &sc.SortOrder); err != nil {
			return nil, err
		}
		resp.StoreCategories = append(resp.StoreCategories, sc)
	}

	isgRows, err := tx.QueryContext(ctx,
		"SELECT item_id, group_id, created_at FROM item_store_groups WHERE item_id IN (SELECT id FROM items WHERE household_id = ?)",
		householdID,
	)
	if err != nil {
		return nil, fmt.Errorf("query item_store_groups: %w", err)
	}
	defer isgRows.Close()
	for isgRows.Next() {
		var isg model.ItemStoreGroup
		var ca string
		if err := isgRows.Scan(&isg.ItemID, &isg.GroupID, &ca); err != nil {
			return nil, err
		}
		isg.CreatedAt, _ = parseTime(ca)
		resp.ItemStoreGroups = append(resp.ItemStoreGroups, isg)
	}

	return resp, nil
}

func (r *Repository) Flush(ctx context.Context, req *model.FlushRequest) error {
	tx, err := r.db.BeginTx(ctx, nil)
	if err != nil {
		return err
	}
	defer tx.Rollback()

	now := time.Now().UTC()
	nowStr := formatTime(now)

	// ADR 0019: delta visibility compares row updated_at against watermarks that
	// are issued in server time, so a client-stamped updated_at (lagging device
	// clock, stale outbox push re-sending old state) can land at or below
	// another device's watermark — making the write invisible to it forever.
	// Every upsert below therefore binds nowStr as updated_at, in both the
	// INSERT and the ON CONFLICT branch; the client-supplied updated_at is
	// never stored. created_at and completed_at keep their client values:
	// they are display/GC data, not delta-filter criteria.

	// Upsert Household if present
	if req.Household != nil {
		// Icon nil = legacy client without the field: preserve the stored icon.
		// Icon non-nil: "" clears (NULL), a value sets it.
		// Currency nil = legacy client without the field: COALESCE preserves the
		// stored currency (column default EUR). Currency never clears.
		hhCurrency := ""
		if req.Household.Currency != nil {
			hhCurrency = *req.Household.Currency
		}
		var err error
		if req.Household.Icon != nil {
			_, err = tx.ExecContext(ctx,
				"UPDATE households SET name = ?, icon = NULLIF(?, ''), currency = COALESCE(NULLIF(?, ''), currency), updated_at = ? WHERE id = ? AND deleted_at IS NULL",
				req.Household.Name, *req.Household.Icon, hhCurrency, nowStr, req.Household.ID,
			)
		} else {
			_, err = tx.ExecContext(ctx,
				"UPDATE households SET name = ?, currency = COALESCE(NULLIF(?, ''), currency), updated_at = ? WHERE id = ? AND deleted_at IS NULL",
				req.Household.Name, hhCurrency, nowStr, req.Household.ID,
			)
		}
		if err != nil {
			return fmt.Errorf("flush household: %w", err)
		}
	}

	// Upsert Store Groups
	for _, sg := range req.StoreGroups {
		daStr := sql.NullString{}
		if sg.DeletedAt != nil {
			daStr = sql.NullString{String: formatTime(*sg.DeletedAt), Valid: true}
		}
		_, err := tx.ExecContext(ctx,
			`INSERT INTO store_groups (id, household_id, name, sort_order, created_at, updated_at, deleted_at)
			 VALUES (?, ?, ?, ?, ?, ?, ?)
			 ON CONFLICT(id) DO UPDATE SET
			   name=excluded.name,
			   sort_order=excluded.sort_order,
			   updated_at=?,
			   deleted_at=excluded.deleted_at`,
			sg.ID, req.HouseholdID, sg.Name, sg.SortOrder, formatTime(sg.CreatedAt), nowStr, daStr, nowStr,
		)
		if err != nil {
			return fmt.Errorf("flush store_group: %w", err)
		}
	}

	// Upsert Stores
	for _, s := range req.Stores {
		daStr := sql.NullString{}
		if s.DeletedAt != nil {
			daStr = sql.NullString{String: formatTime(*s.DeletedAt), Valid: true}
		}
		_, err := tx.ExecContext(ctx,
			`INSERT INTO stores (id, household_id, name, sort_order, group_id, created_at, updated_at, deleted_at)
			 VALUES (?, ?, ?, ?, ?, ?, ?, ?)
			 ON CONFLICT(id) DO UPDATE SET
			   name=excluded.name,
			   sort_order=excluded.sort_order,
			   group_id=excluded.group_id,
			   updated_at=?,
			   deleted_at=excluded.deleted_at`,
			s.ID, req.HouseholdID, s.Name, s.SortOrder, s.GroupID, formatTime(s.CreatedAt), nowStr, daStr, nowStr,
		)
		if err != nil {
			return fmt.Errorf("flush store: %w", err)
		}
	}

	// Upsert Categories
	for _, c := range req.Categories {
		daStr := sql.NullString{}
		if c.DeletedAt != nil {
			daStr = sql.NullString{String: formatTime(*c.DeletedAt), Valid: true}
		}
		_, err := tx.ExecContext(ctx,
			`INSERT INTO categories (id, household_id, name, emoji, sort_order, created_at, updated_at, deleted_at)
			 VALUES (?, ?, ?, ?, ?, ?, ?, ?)
			 ON CONFLICT(id) DO UPDATE SET
			   name=excluded.name,
			   emoji=excluded.emoji,
			   sort_order=excluded.sort_order,
			   updated_at=?,
			   deleted_at=excluded.deleted_at`,
			c.ID, req.HouseholdID, c.Name, c.Emoji, c.SortOrder, formatTime(c.CreatedAt), nowStr, daStr, nowStr,
		)
		if err != nil {
			return fmt.Errorf("flush category: %w", err)
		}
	}

	// Upsert Items
	for _, it := range req.Items {
		daStr := sql.NullString{}
		if it.DeletedAt != nil {
			daStr = sql.NullString{String: formatTime(*it.DeletedAt), Valid: true}
		}
		linksJSON := "[]"
		if len(it.Links) > 0 {
			if b, err := json.Marshal(it.Links); err == nil {
				linksJSON = string(b)
			}
		}
		_, err := tx.ExecContext(ctx,
			`INSERT INTO items (id, household_id, category_id, name, notes, type, default_unit, reference_size, sort_order, links, created_at, updated_at, deleted_at)
			 VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
			 ON CONFLICT(id) DO UPDATE SET
			   category_id=excluded.category_id,
			   name=excluded.name,
			   notes=excluded.notes,
			   type=excluded.type,
			   default_unit=excluded.default_unit,
			   reference_size=excluded.reference_size,
			   sort_order=excluded.sort_order,
			   links=excluded.links,
			   updated_at=?,
			   deleted_at=excluded.deleted_at`,
			it.ID, req.HouseholdID, it.CategoryID, it.Name, it.Notes, it.Type, it.DefaultUnit, it.ReferenceSize, it.SortOrder, linksJSON, formatTime(it.CreatedAt), nowStr, daStr, nowStr,
		)
		if err != nil {
			return fmt.Errorf("flush item: %w", err)
		}
	}

	// Upsert List Entries
	// Usage stats: diff each incoming entry against its stored state so check /
	// un-check / add transitions land in household_monthly_stats (undo decrements).
	var statsChecked, statsAdded int
	for _, le := range req.ListEntries {
		doneInt := 0
		if le.Done {
			doneInt = 1
		}

		var existingDone sql.NullInt64
		switch err := tx.QueryRowContext(ctx,
			"SELECT done FROM list_entries WHERE household_id = ? AND item_id = ?",
			req.HouseholdID, le.ItemID,
		).Scan(&existingDone); {
		case errors.Is(err, sql.ErrNoRows):
			statsAdded++
			if le.Done {
				statsChecked++
			}
		case err != nil:
			return fmt.Errorf("read list_entry state: %w", err)
		case existingDone.Int64 == 0 && doneInt == 1:
			statsChecked++
		case existingDone.Int64 == 1 && doneInt == 0:
			statsChecked--
		}

		compAtStr := sql.NullString{}
		if le.CompletedAt != nil {
			compAtStr = sql.NullString{String: formatTime(*le.CompletedAt), Valid: true}
		}
		_, err := tx.ExecContext(ctx,
			`INSERT INTO list_entries (id, household_id, item_id, quantity, unit, comment, done, completed_at, created_by, created_at, updated_at)
			 VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
			 ON CONFLICT(household_id, item_id) DO UPDATE SET
			   quantity=excluded.quantity,
			   unit=excluded.unit,
			   comment=excluded.comment,
			   done=excluded.done,
			   completed_at=excluded.completed_at,
			   updated_at=?`,
			le.ID, req.HouseholdID, le.ItemID, le.Quantity, le.Unit, le.Comment, doneInt, compAtStr, le.CreatedBy, formatTime(le.CreatedAt), nowStr, nowStr,
		)
		if err != nil {
			return fmt.Errorf("flush list_entry: %w", err)
		}
	}

	// Apply the accumulated entry stats to this month's row (floored at zero
	// so concurrent un-check flushes can't drive it negative).
	if statsChecked != 0 || statsAdded != 0 {
		now := time.Now().UTC()
		_, err := tx.ExecContext(ctx,
			`INSERT INTO household_monthly_stats (household_id, year, month, items_checked, items_added, updated_at)
			 VALUES (?, ?, ?, ?, ?, ?)
			 ON CONFLICT(household_id, year, month) DO UPDATE SET
			   items_checked = CASE
			     WHEN household_monthly_stats.items_checked + excluded.items_checked < 0 THEN 0
			     ELSE household_monthly_stats.items_checked + excluded.items_checked END,
			   items_added = household_monthly_stats.items_added + excluded.items_added,
			   updated_at = excluded.updated_at`,
			req.HouseholdID, now.Year(), int(now.Month()), statsChecked, statsAdded, formatTime(now),
		)
		if err != nil {
			return fmt.Errorf("update household monthly stats: %w", err)
		}
	}

	// Upsert ItemStores (reconciled). Empty membership = legacy client → MEMBER;
	// anything outside the known set falls back to MEMBER rather than failing
	// the whole flush (mixed-version households).
	for _, is := range req.ItemStores {
		membership := is.Membership
		switch membership {
		case "MEMBER", "EXCLUDED", "METADATA":
		default:
			membership = "MEMBER"
		}
		_, err := tx.ExecContext(ctx,
			`INSERT INTO item_stores (item_id, store_id, membership, favorite, price_minor, created_at) VALUES (?, ?, ?, ?, ?, ?)
			 ON CONFLICT(item_id, store_id) DO UPDATE SET membership=excluded.membership, favorite=excluded.favorite, price_minor=excluded.price_minor`,
			is.ItemID, is.StoreID, membership, is.Favorite, is.Price, formatTime(is.CreatedAt),
		)
		if err != nil {
			return fmt.Errorf("flush item_store: %w", err)
		}
	}

	// Upsert ItemStoreGroups (reconciled)
	for _, isg := range req.ItemStoreGroups {
		_, err := tx.ExecContext(ctx,
			"INSERT INTO item_store_groups (item_id, group_id, created_at) VALUES (?, ?, ?) ON CONFLICT(item_id, group_id) DO NOTHING",
			isg.ItemID, isg.GroupID, formatTime(isg.CreatedAt),
		)
		if err != nil {
			return fmt.Errorf("flush item_store_group: %w", err)
		}
	}

	// Upsert StoreCategories
	for _, sc := range req.StoreCategories {
		_, err := tx.ExecContext(ctx,
			`INSERT INTO store_categories (store_id, category_id, sort_order) VALUES (?, ?, ?)
			 ON CONFLICT(store_id, category_id) DO UPDATE SET sort_order=excluded.sort_order`,
			sc.StoreID, sc.CategoryID, sc.SortOrder,
		)
		if err != nil {
			return fmt.Errorf("flush store_category: %w", err)
		}
	}

	// Soft Deletions
	for _, id := range req.DeletedStores {
		_, err := tx.ExecContext(ctx, "UPDATE stores SET deleted_at = ?, updated_at = ? WHERE id = ? AND household_id = ?", nowStr, nowStr, id, req.HouseholdID)
		if err != nil {
			return err
		}
	}
	for _, id := range req.DeletedCategories {
		_, err := tx.ExecContext(ctx, "UPDATE categories SET deleted_at = ?, updated_at = ? WHERE id = ? AND household_id = ?", nowStr, nowStr, id, req.HouseholdID)
		if err != nil {
			return err
		}
	}
	for _, id := range req.DeletedItems {
		_, err := tx.ExecContext(ctx, "UPDATE items SET deleted_at = ?, updated_at = ? WHERE id = ? AND household_id = ?", nowStr, nowStr, id, req.HouseholdID)
		if err != nil {
			return err
		}
	}
	for _, id := range req.DeletedEntries {
		_, err := tx.ExecContext(ctx, "DELETE FROM list_entries WHERE id = ? AND household_id = ?", id, req.HouseholdID)
		if err != nil {
			return err
		}
	}

	// Join-row deletions travel as composite ids ("itemId:storeId", …): the
	// flushing client deleted the row, so there is nothing to push but the key.
	// Without these, the full reconcile on other devices would resurrect the
	// deleted pairs on every pull (ADR 0020). Household-scoped via the parent.
	for _, composite := range req.DeletedItemStores {
		itemID, storeID, ok := strings.Cut(composite, ":")
		if !ok {
			continue
		}
		_, err := tx.ExecContext(ctx,
			"DELETE FROM item_stores WHERE item_id = ? AND store_id = ? AND item_id IN (SELECT id FROM items WHERE household_id = ?)",
			itemID, storeID, req.HouseholdID)
		if err != nil {
			return err
		}
	}
	for _, composite := range req.DeletedStoreCategories {
		storeID, categoryID, ok := strings.Cut(composite, ":")
		if !ok {
			continue
		}
		_, err := tx.ExecContext(ctx,
			"DELETE FROM store_categories WHERE store_id = ? AND category_id = ? AND store_id IN (SELECT id FROM stores WHERE household_id = ?)",
			storeID, categoryID, req.HouseholdID)
		if err != nil {
			return err
		}
	}
	for _, composite := range req.DeletedItemStoreGroups {
		itemID, groupID, ok := strings.Cut(composite, ":")
		if !ok {
			continue
		}
		_, err := tx.ExecContext(ctx,
			"DELETE FROM item_store_groups WHERE item_id = ? AND group_id = ? AND item_id IN (SELECT id FROM items WHERE household_id = ?)",
			itemID, groupID, req.HouseholdID)
		if err != nil {
			return err
		}
	}

	return tx.Commit()
}
