package repository

import (
	"database/sql"
	"errors"
	"time"

	"net.marvinweber.simsli/server/internal/database"
)

var (
	ErrNotFound = errors.New("resource not found")
	// HH-9 fallback for rows that predate the column or hold an empty value;
	// matches the households.currency column default.
	defaultCurrency = "EUR"
)

type Repository struct {
	db *database.DB
}

func New(db *database.DB) *Repository {
	return &Repository{db: db}
}

// Fixed-width 9-digit UTC format so SQLite TEXT comparisons (updated_at > ?)
// always match chronological order (RFC3339Nano strips trailing zeros, which
// breaks lexicographical comparison because 'Z' > '0'..'9' and 'Z' > '.').
const sqliteTimeFormat = "2006-01-02T15:04:05.000000000Z"

func formatTime(t time.Time) string {
	return t.UTC().Format(sqliteTimeFormat)
}

func parseTime(s string) (time.Time, error) {
	return time.Parse(time.RFC3339Nano, s)
}

func parseNullTime(s sql.NullString) *time.Time {
	if !s.Valid || s.String == "" {
		return nil
	}
	t, err := time.Parse(time.RFC3339Nano, s.String)
	if err != nil {
		return nil
	}
	return &t
}
