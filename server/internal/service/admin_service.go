package service

import (
	"context"
	"time"

	"net.marvinweber.simsli/server/internal/model"
)

// UsageOverview bundles the aggregate usage metrics shown on the admin dashboard.
type UsageOverview struct {
	VersionDistribution []model.VersionDistribution
	MonthlyActivity     []model.MonthlyActivity
	ActiveUsers24h      int
}

func (s *Service) GetUsageOverview(ctx context.Context) UsageOverview {
	dist, _ := s.repo.GetVersionDistribution(ctx)
	activity, _ := s.repo.GetMonthlyActivity(ctx, 12)
	active, _ := s.repo.CountUsersSeenSince(ctx, time.Now().UTC().Add(-24*time.Hour))
	return UsageOverview{
		VersionDistribution: dist,
		MonthlyActivity:     activity,
		ActiveUsers24h:      active,
	}
}

func (s *Service) BrowseTable(ctx context.Context, table, householdID string, limit, offset int) ([]string, [][]string, int, error) {
	return s.repo.BrowseTable(ctx, table, householdID, limit, offset)
}
