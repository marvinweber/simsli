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

func formatTime(t time.Time) string {
	return t.UTC().Format(time.RFC3339Nano)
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
