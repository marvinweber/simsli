package repository

import (
	"context"
	"database/sql"
	"errors"
	"fmt"
	"time"

	"github.com/google/uuid"
	"net.marvinweber.simsli/server/internal/model"
)

// --- Households & Members ---

func (r *Repository) CreateHouseholdWithOwner(ctx context.Context, hh *model.Household, ownerUserID string) error {
	tx, err := r.db.BeginTx(ctx, nil)
	if err != nil {
		return err
	}
	defer tx.Rollback()

	now := time.Now().UTC()
	hh.CreatedAt = now
	hh.UpdatedAt = now
	if hh.ID == "" {
		hh.ID = uuid.NewString()
	}
	if hh.Plan == "" {
		hh.Plan = "free"
	}
	if hh.Status == "" {
		hh.Status = "active"
	}

	_, err = tx.ExecContext(ctx,
		"INSERT INTO households (id, name, plan, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
		hh.ID, hh.Name, hh.Plan, hh.Status, formatTime(hh.CreatedAt), formatTime(hh.UpdatedAt),
	)
	if err != nil {
		return fmt.Errorf("failed to insert household: %w", err)
	}

	memberID := uuid.NewString()
	_, err = tx.ExecContext(ctx,
		"INSERT INTO household_members (id, household_id, user_id, role, joined_at, updated_at) VALUES (?, ?, ?, 'owner', ?, ?)",
		memberID, hh.ID, ownerUserID, formatTime(now), formatTime(now),
	)
	if err != nil {
		return fmt.Errorf("failed to add owner to household: %w", err)
	}

	return tx.Commit()
}

func (r *Repository) AddHouseholdMember(ctx context.Context, householdID, userID, role string) error {
	nowStr := formatTime(time.Now().UTC())
	memberID := uuid.NewString()
	_, err := r.db.ExecContext(ctx,
		"INSERT INTO household_members (id, household_id, user_id, role, joined_at, updated_at) VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT(household_id, user_id) DO NOTHING",
		memberID, householdID, userID, role, nowStr, nowStr,
	)
	return err
}

func (r *Repository) GetHousehold(ctx context.Context, id string) (*model.Household, error) {
	row := r.db.QueryRowContext(ctx,
		"SELECT id, name, icon, currency, plan, status, current_period_end, created_at, updated_at, deleted_at FROM households WHERE id = ?",
		id,
	)
	var hh model.Household
	var cpe, da sql.NullString
	var icon, currency sql.NullString
	var ca, ua string
	if err := row.Scan(&hh.ID, &hh.Name, &icon, &currency, &hh.Plan, &hh.Status, &cpe, &ca, &ua, &da); err != nil {
		if errors.Is(err, sql.ErrNoRows) {
			return nil, ErrNotFound
		}
		return nil, err
	}
	hh.CreatedAt, _ = parseTime(ca)
	hh.UpdatedAt, _ = parseTime(ua)
	hh.CurrentPeriodEnd = parseNullTime(cpe)
	hh.DeletedAt = parseNullTime(da)
	if icon.Valid && icon.String != "" {
		hh.Icon = &icon.String
	}
	// Column is NOT NULL DEFAULT 'EUR'; the fallback only guards an empty value.
	if currency.Valid && currency.String != "" {
		hh.Currency = &currency.String
	} else {
		hh.Currency = &defaultCurrency
	}
	return &hh, nil
}

func (r *Repository) ListHouseholds(ctx context.Context, limit, offset int) ([]model.Household, error) {
	rows, err := r.db.QueryContext(ctx,
		"SELECT id, name, icon, currency, plan, status, current_period_end, created_at, updated_at, deleted_at FROM households WHERE deleted_at IS NULL ORDER BY created_at DESC LIMIT ? OFFSET ?",
		limit, offset,
	)
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	var list []model.Household
	for rows.Next() {
		var hh model.Household
		var cpe, da sql.NullString
		var icon, currency sql.NullString
		var ca, ua string
		if err := rows.Scan(&hh.ID, &hh.Name, &icon, &currency, &hh.Plan, &hh.Status, &cpe, &ca, &ua, &da); err != nil {
			return nil, err
		}
		hh.CreatedAt, _ = parseTime(ca)
		hh.UpdatedAt, _ = parseTime(ua)
		hh.CurrentPeriodEnd = parseNullTime(cpe)
		hh.DeletedAt = parseNullTime(da)
		if icon.Valid && icon.String != "" {
			hh.Icon = &icon.String
		}
		if currency.Valid && currency.String != "" {
			hh.Currency = &currency.String
		} else {
			hh.Currency = &defaultCurrency
		}
		list = append(list, hh)
	}
	return list, rows.Err()
}

func (r *Repository) CountHouseholds(ctx context.Context) (int, error) {
	var count int
	err := r.db.QueryRowContext(ctx, "SELECT COUNT(*) FROM households WHERE deleted_at IS NULL").Scan(&count)
	return count, err
}

func (r *Repository) GetUserMemberships(ctx context.Context, userID string) ([]model.HouseholdMember, error) {
	rows, err := r.db.QueryContext(ctx,
		"SELECT id, household_id, user_id, role, joined_at, updated_at FROM household_members WHERE user_id = ?",
		userID,
	)
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	var members []model.HouseholdMember
	for rows.Next() {
		var m model.HouseholdMember
		var ja, ua string
		if err := rows.Scan(&m.ID, &m.HouseholdID, &m.UserID, &m.Role, &ja, &ua); err != nil {
			return nil, err
		}
		m.JoinedAt, _ = parseTime(ja)
		m.UpdatedAt, _ = parseTime(ua)
		members = append(members, m)
	}
	return members, rows.Err()
}

func (r *Repository) GetHouseholdMembers(ctx context.Context, householdID string) ([]model.HouseholdMember, error) {
	rows, err := r.db.QueryContext(ctx,
		`SELECT hm.id, hm.household_id, hm.user_id, hm.role, hm.joined_at, hm.updated_at, u.email
		 FROM household_members hm
		 JOIN users u ON u.id = hm.user_id
		 WHERE hm.household_id = ?
		 ORDER BY CASE WHEN hm.role = 'owner' THEN 0 ELSE 1 END, hm.joined_at ASC`,
		householdID,
	)
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	var members []model.HouseholdMember
	for rows.Next() {
		var m model.HouseholdMember
		var ja, ua string
		if err := rows.Scan(&m.ID, &m.HouseholdID, &m.UserID, &m.Role, &ja, &ua, &m.Email); err != nil {
			return nil, err
		}
		m.JoinedAt, _ = parseTime(ja)
		m.UpdatedAt, _ = parseTime(ua)
		members = append(members, m)
	}
	return members, rows.Err()
}

func (r *Repository) IsHouseholdMember(ctx context.Context, householdID, userID string) (bool, error) {
	var exists int
	err := r.db.QueryRowContext(ctx,
		"SELECT 1 FROM household_members WHERE household_id = ? AND user_id = ?",
		householdID, userID,
	).Scan(&exists)
	if errors.Is(err, sql.ErrNoRows) {
		return false, nil
	}
	return err == nil, err
}

func (r *Repository) IsHouseholdOwner(ctx context.Context, householdID, userID string) (bool, error) {
	var exists int
	err := r.db.QueryRowContext(ctx,
		"SELECT 1 FROM household_members WHERE household_id = ? AND user_id = ? AND role = 'owner'",
		householdID, userID,
	).Scan(&exists)
	if errors.Is(err, sql.ErrNoRows) {
		return false, nil
	}
	return err == nil, err
}

func (r *Repository) RemoveHouseholdMember(ctx context.Context, householdID, targetUserID string) error {
	_, err := r.db.ExecContext(ctx,
		"DELETE FROM household_members WHERE household_id = ? AND user_id = ?",
		householdID, targetUserID,
	)
	return err
}

func (r *Repository) SoftDeleteHousehold(ctx context.Context, householdID string) error {
	now := formatTime(time.Now().UTC())
	_, err := r.db.ExecContext(ctx, "UPDATE households SET deleted_at = ?, updated_at = ? WHERE id = ?", now, now, householdID)
	return err
}

func (r *Repository) UpdateHousehold(ctx context.Context, householdID, name string) error {
	now := formatTime(time.Now().UTC())
	_, err := r.db.ExecContext(ctx, "UPDATE households SET name = ?, updated_at = ? WHERE id = ? AND deleted_at IS NULL", name, now, householdID)
	return err
}

// GetHouseholdStats returns the household's monthly activity rows, newest
// first. Months without recorded activity are absent — the client renders a
// continuous timeline by filling them with zeros.
func (r *Repository) GetHouseholdStats(ctx context.Context, householdID string) ([]model.MonthlyStats, error) {
	rows, err := r.db.QueryContext(ctx,
		"SELECT year, month, items_checked, items_added FROM household_monthly_stats WHERE household_id = ? ORDER BY year DESC, month DESC",
		householdID,
	)
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	var stats []model.MonthlyStats
	for rows.Next() {
		var m model.MonthlyStats
		if err := rows.Scan(&m.Year, &m.Month, &m.ItemsChecked, &m.ItemsAdded); err != nil {
			return nil, err
		}
		stats = append(stats, m)
	}
	return stats, rows.Err()
}

// --- Invites ---

func (r *Repository) CreateInviteToken(ctx context.Context, token *model.InviteToken) error {
	_, err := r.db.ExecContext(ctx,
		"INSERT INTO invite_tokens (token, household_id, created_by, created_at, expires_at) VALUES (?, ?, ?, ?, ?)",
		token.Token, token.HouseholdID, token.CreatedBy, formatTime(token.CreatedAt), formatTime(token.ExpiresAt),
	)
	return err
}

func (r *Repository) GetInviteToken(ctx context.Context, token string) (*model.InviteToken, error) {
	row := r.db.QueryRowContext(ctx,
		"SELECT token, household_id, created_by, created_at, expires_at, used_at, used_by FROM invite_tokens WHERE token = ?",
		token,
	)
	var it model.InviteToken
	var ca, ea string
	var ua, ub sql.NullString
	if err := row.Scan(&it.Token, &it.HouseholdID, &it.CreatedBy, &ca, &ea, &ua, &ub); err != nil {
		if errors.Is(err, sql.ErrNoRows) {
			return nil, ErrNotFound
		}
		return nil, err
	}
	it.CreatedAt, _ = parseTime(ca)
	it.ExpiresAt, _ = parseTime(ea)
	it.UsedAt = parseNullTime(ua)
	if ub.Valid {
		it.UsedBy = &ub.String
	}
	return &it, nil
}

func (r *Repository) AcceptInvite(ctx context.Context, token, userID string) (string, error) {
	tx, err := r.db.BeginTx(ctx, nil)
	if err != nil {
		return "", err
	}
	defer tx.Rollback()

	now := time.Now().UTC()
	nowStr := formatTime(now)

	// 1. Fetch token and lock
	var householdID string
	var expiresAtStr string
	var usedAt sql.NullString
	err = tx.QueryRowContext(ctx,
		"SELECT household_id, expires_at, used_at FROM invite_tokens WHERE token = ?",
		token,
	).Scan(&householdID, &expiresAtStr, &usedAt)
	if err != nil {
		if errors.Is(err, sql.ErrNoRows) {
			return "", errors.New("invite token not found")
		}
		return "", err
	}

	if usedAt.Valid {
		return "", errors.New("invite token already used")
	}

	exp, _ := parseTime(expiresAtStr)
	if now.After(exp) {
		return "", errors.New("invite token expired")
	}

	// 2. Mark token used
	_, err = tx.ExecContext(ctx,
		"UPDATE invite_tokens SET used_at = ?, used_by = ? WHERE token = ?",
		nowStr, userID, token,
	)
	if err != nil {
		return "", err
	}

	// 3. Delete the caller's current household if they are its sole owner (HH-4:
	// "join deletes a sole-owned current household, leaves a shared one"). The
	// ON DELETE CASCADE removes memberships and all household data with it.
	var soleOwnedHousehold sql.NullString
	err = tx.QueryRowContext(ctx,
		"SELECT hm.household_id FROM household_members hm "+
			"WHERE hm.user_id = ? AND hm.role = 'owner' "+
			"AND (SELECT COUNT(*) FROM household_members WHERE household_id = hm.household_id) = 1",
		userID,
	).Scan(&soleOwnedHousehold)
	if err != nil && !errors.Is(err, sql.ErrNoRows) {
		return "", err
	}
	if soleOwnedHousehold.Valid {
		_, err = tx.ExecContext(ctx, "DELETE FROM households WHERE id = ?", soleOwnedHousehold.String)
		if err != nil {
			return "", fmt.Errorf("failed to delete previous household: %w", err)
		}
	}

	// 4. Add to new household as member
	memberID := uuid.NewString()
	_, err = tx.ExecContext(ctx,
		"INSERT INTO household_members (id, household_id, user_id, role, joined_at, updated_at) VALUES (?, ?, ?, 'member', ?, ?) ON CONFLICT(household_id, user_id) DO NOTHING",
		memberID, householdID, userID, nowStr, nowStr,
	)
	if err != nil {
		return "", fmt.Errorf("failed to join household: %w", err)
	}

	if err := tx.Commit(); err != nil {
		return "", err
	}

	return householdID, nil
}
