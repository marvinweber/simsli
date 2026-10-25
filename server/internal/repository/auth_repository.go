package repository

import (
	"context"
	"database/sql"
	"errors"
	"time"

	"github.com/google/uuid"
	"net.marvinweber.simsli/server/internal/model"
)

// --- Users ---

func (r *Repository) GetUserByEmail(ctx context.Context, email string) (*model.User, error) {
	row := r.db.QueryRowContext(ctx, "SELECT id, email, last_seen_at, last_app_version, created_at, updated_at FROM users WHERE email = ?", email)
	var u model.User
	var ca, ua string
	var lsa, lav sql.NullString
	if err := row.Scan(&u.ID, &u.Email, &lsa, &lav, &ca, &ua); err != nil {
		if errors.Is(err, sql.ErrNoRows) {
			return nil, ErrNotFound
		}
		return nil, err
	}
	u.CreatedAt, _ = parseTime(ca)
	u.UpdatedAt, _ = parseTime(ua)
	u.LastSeenAt = parseNullTime(lsa)
	if lav.Valid && lav.String != "" {
		u.LastAppVersion = &lav.String
	}
	return &u, nil
}

func (r *Repository) GetUserByID(ctx context.Context, id string) (*model.User, error) {
	row := r.db.QueryRowContext(ctx, "SELECT id, email, last_seen_at, last_app_version, created_at, updated_at FROM users WHERE id = ?", id)
	var u model.User
	var ca, ua string
	var lsa, lav sql.NullString
	if err := row.Scan(&u.ID, &u.Email, &lsa, &lav, &ca, &ua); err != nil {
		if errors.Is(err, sql.ErrNoRows) {
			return nil, ErrNotFound
		}
		return nil, err
	}
	u.CreatedAt, _ = parseTime(ca)
	u.UpdatedAt, _ = parseTime(ua)
	u.LastSeenAt = parseNullTime(lsa)
	if lav.Valid && lav.String != "" {
		u.LastAppVersion = &lav.String
	}
	return &u, nil
}

func (r *Repository) CreateUser(ctx context.Context, user *model.User) error {
	now := time.Now().UTC()
	user.CreatedAt = now
	user.UpdatedAt = now
	if user.ID == "" {
		user.ID = uuid.NewString()
	}

	_, err := r.db.ExecContext(ctx,
		"INSERT INTO users (id, email, created_at, updated_at) VALUES (?, ?, ?, ?)",
		user.ID, user.Email, formatTime(user.CreatedAt), formatTime(user.UpdatedAt),
	)
	return err
}

func (r *Repository) ListUsers(ctx context.Context, limit, offset int) ([]model.User, error) {
	rows, err := r.db.QueryContext(ctx, "SELECT id, email, last_seen_at, last_app_version, created_at, updated_at FROM users ORDER BY created_at DESC LIMIT ? OFFSET ?", limit, offset)
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	var users []model.User
	for rows.Next() {
		var u model.User
		var ca, ua string
		var lsa, lav sql.NullString
		if err := rows.Scan(&u.ID, &u.Email, &lsa, &lav, &ca, &ua); err != nil {
			return nil, err
		}
		u.CreatedAt, _ = parseTime(ca)
		u.UpdatedAt, _ = parseTime(ua)
		u.LastSeenAt = parseNullTime(lsa)
		if lav.Valid && lav.String != "" {
			u.LastAppVersion = &lav.String
		}
		users = append(users, u)
	}
	return users, rows.Err()
}

func (r *Repository) CountUsers(ctx context.Context) (int, error) {
	var count int
	err := r.db.QueryRowContext(ctx, "SELECT COUNT(*) FROM users").Scan(&count)
	return count, err
}

// TouchUserVersion records the client-reported app version on the user row.
// The WHERE clause throttles the write: it only lands when the version changed
// or the previous last_seen_at is older than an hour, so steady-state refresh
// traffic writes nothing. Best-effort — errors are ignored by callers.
func (r *Repository) TouchUserVersion(ctx context.Context, userID, appVersion string) error {
	now := formatTime(time.Now().UTC())
	staleBefore := formatTime(time.Now().UTC().Add(-time.Hour))
	_, err := r.db.ExecContext(ctx,
		`UPDATE users SET last_seen_at = ?, last_app_version = ?
		 WHERE id = ?
		   AND (last_app_version IS NULL OR last_app_version != ?
		        OR last_seen_at IS NULL OR last_seen_at < ?)`,
		now, appVersion, userID, appVersion, staleBefore,
	)
	return err
}

// GetVersionDistribution aggregates the app versions users last reported.
func (r *Repository) GetVersionDistribution(ctx context.Context) ([]model.VersionDistribution, error) {
	rows, err := r.db.QueryContext(ctx,
		`SELECT last_app_version, COUNT(*)
		 FROM users
		 WHERE last_app_version IS NOT NULL AND last_app_version != ''
		 GROUP BY last_app_version
		 ORDER BY COUNT(*) DESC`,
	)
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	var dist []model.VersionDistribution
	for rows.Next() {
		var v model.VersionDistribution
		if err := rows.Scan(&v.AppVersion, &v.Users); err != nil {
			return nil, err
		}
		dist = append(dist, v)
	}
	return dist, rows.Err()
}

// GetMonthlyActivity returns summed checked/added counters per month, newest first.
func (r *Repository) GetMonthlyActivity(ctx context.Context, limit int) ([]model.MonthlyActivity, error) {
	rows, err := r.db.QueryContext(ctx,
		`SELECT year, month, SUM(items_checked), SUM(items_added)
		 FROM household_monthly_stats
		 GROUP BY year, month
		 ORDER BY year DESC, month DESC
		 LIMIT ?`,
		limit,
	)
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	var activity []model.MonthlyActivity
	for rows.Next() {
		var a model.MonthlyActivity
		if err := rows.Scan(&a.Year, &a.Month, &a.Checked, &a.Added); err != nil {
			return nil, err
		}
		activity = append(activity, a)
	}
	return activity, rows.Err()
}

// CountUsersSeenSince counts users whose last reported activity is after t.
func (r *Repository) CountUsersSeenSince(ctx context.Context, t time.Time) (int, error) {
	var count int
	err := r.db.QueryRowContext(ctx,
		"SELECT COUNT(*) FROM users WHERE last_seen_at IS NOT NULL AND last_seen_at >= ?",
		formatTime(t),
	).Scan(&count)
	return count, err
}

// --- Magic Links ---

func (r *Repository) CreateMagicLink(ctx context.Context, link *model.MagicLink) error {
	_, err := r.db.ExecContext(ctx,
		"INSERT INTO magic_links (token, email, created_at, expires_at) VALUES (?, ?, ?, ?)",
		link.Token, link.Email, formatTime(link.CreatedAt), formatTime(link.ExpiresAt),
	)
	return err
}

func (r *Repository) GetMagicLink(ctx context.Context, token string) (*model.MagicLink, error) {
	row := r.db.QueryRowContext(ctx, "SELECT token, email, created_at, expires_at, used_at FROM magic_links WHERE token = ?", token)
	var ml model.MagicLink
	var ca, ea string
	var ua sql.NullString
	if err := row.Scan(&ml.Token, &ml.Email, &ca, &ea, &ua); err != nil {
		if errors.Is(err, sql.ErrNoRows) {
			return nil, ErrNotFound
		}
		return nil, err
	}
	ml.CreatedAt, _ = parseTime(ca)
	ml.ExpiresAt, _ = parseTime(ea)
	ml.UsedAt = parseNullTime(ua)
	return &ml, nil
}

func (r *Repository) MarkMagicLinkUsed(ctx context.Context, token string) error {
	now := formatTime(time.Now().UTC())
	_, err := r.db.ExecContext(ctx, "UPDATE magic_links SET used_at = ? WHERE token = ?", now, token)
	return err
}

func (r *Repository) ListPendingMagicLinks(ctx context.Context, limit int) ([]model.MagicLink, error) {
	nowStr := formatTime(time.Now().UTC())
	rows, err := r.db.QueryContext(ctx,
		"SELECT token, email, created_at, expires_at FROM magic_links WHERE used_at IS NULL AND expires_at > ? ORDER BY created_at DESC LIMIT ?",
		nowStr, limit,
	)
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	var links []model.MagicLink
	for rows.Next() {
		var ml model.MagicLink
		var ca, ea string
		if err := rows.Scan(&ml.Token, &ml.Email, &ca, &ea); err != nil {
			return nil, err
		}
		ml.CreatedAt, _ = parseTime(ca)
		ml.ExpiresAt, _ = parseTime(ea)
		links = append(links, ml)
	}
	return links, rows.Err()
}

// --- Refresh Tokens ---

func (r *Repository) CreateRefreshToken(ctx context.Context, rt *model.RefreshToken) error {
	_, err := r.db.ExecContext(ctx,
		"INSERT INTO refresh_tokens (token_hash, user_id, expires_at) VALUES (?, ?, ?)",
		rt.TokenHash, rt.UserID, formatTime(rt.ExpiresAt),
	)
	return err
}

func (r *Repository) GetRefreshToken(ctx context.Context, tokenHash string) (*model.RefreshToken, error) {
	row := r.db.QueryRowContext(ctx, "SELECT token_hash, user_id, expires_at, revoked_at FROM refresh_tokens WHERE token_hash = ?", tokenHash)
	var rt model.RefreshToken
	var ea string
	var ra sql.NullString
	if err := row.Scan(&rt.TokenHash, &rt.UserID, &ea, &ra); err != nil {
		if errors.Is(err, sql.ErrNoRows) {
			return nil, ErrNotFound
		}
		return nil, err
	}
	rt.ExpiresAt, _ = parseTime(ea)
	rt.RevokedAt = parseNullTime(ra)
	return &rt, nil
}

func (r *Repository) RevokeRefreshToken(ctx context.Context, tokenHash string) error {
	now := formatTime(time.Now().UTC())
	_, err := r.db.ExecContext(ctx, "UPDATE refresh_tokens SET revoked_at = ? WHERE token_hash = ?", now, tokenHash)
	return err
}
