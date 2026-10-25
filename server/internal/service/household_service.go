package service

import (
	"context"
	"errors"
	"math/rand"
	"time"

	"github.com/google/uuid"
	"net.marvinweber.simsli/server/internal/model"
)

func (s *Service) CreateHousehold(ctx context.Context, userID, householdID, name string) (*model.Household, error) {
	if householdID == "" {
		householdID = uuid.NewString()
	}
	if name == "" {
		name = "My Household"
	}

	hh := &model.Household{
		ID:   householdID,
		Name: name,
	}

	if err := s.repo.CreateHouseholdWithOwner(ctx, hh, userID); err != nil {
		return nil, err
	}

	s.hub.Broadcast(householdID)
	return s.repo.GetHousehold(ctx, householdID)
}

func (s *Service) GetHousehold(ctx context.Context, userID, householdID string) (*model.Household, error) {
	isMember, err := s.repo.IsHouseholdMember(ctx, householdID, userID)
	if err != nil {
		return nil, err
	}
	if !isMember {
		return nil, ErrForbidden
	}
	return s.repo.GetHousehold(ctx, householdID)
}

func (s *Service) GetUserMemberships(ctx context.Context, userID string) ([]model.HouseholdMember, error) {
	return s.repo.GetUserMemberships(ctx, userID)
}

func (s *Service) UpdateHousehold(ctx context.Context, userID, householdID, name string) error {
	isOwner, err := s.repo.IsHouseholdOwner(ctx, householdID, userID)
	if err != nil {
		return err
	}
	if !isOwner {
		return ErrForbidden
	}
	if err := s.repo.UpdateHousehold(ctx, householdID, name); err != nil {
		return err
	}
	s.hub.Broadcast(householdID)
	return nil
}

func (s *Service) GetHouseholdMembers(ctx context.Context, userID, householdID string) ([]model.HouseholdMember, error) {
	isMember, err := s.repo.IsHouseholdMember(ctx, householdID, userID)
	if err != nil {
		return nil, err
	}
	if !isMember {
		return nil, ErrForbidden
	}
	return s.repo.GetHouseholdMembers(ctx, householdID)
}

func (s *Service) GetHouseholdStats(ctx context.Context, userID, householdID string) (*model.HouseholdStatsResponse, error) {
	isMember, err := s.repo.IsHouseholdMember(ctx, householdID, userID)
	if err != nil {
		return nil, err
	}
	if !isMember {
		return nil, ErrForbidden
	}

	months, err := s.repo.GetHouseholdStats(ctx, householdID)
	if err != nil {
		return nil, err
	}
	if months == nil {
		months = []model.MonthlyStats{}
	}
	return &model.HouseholdStatsResponse{Months: months}, nil
}

func (s *Service) RemoveHouseholdMember(ctx context.Context, requesterUserID, householdID, targetUserID string) error {
	isOwner, err := s.repo.IsHouseholdOwner(ctx, householdID, requesterUserID)
	if err != nil {
		return err
	}
	if !isOwner {
		return ErrForbidden
	}
	if requesterUserID == targetUserID {
		return errors.New("household owner cannot remove themselves")
	}

	if err := s.repo.RemoveHouseholdMember(ctx, householdID, targetUserID); err != nil {
		return err
	}

	s.hub.Broadcast(householdID)
	return nil
}

func (s *Service) CreateInvite(ctx context.Context, userID, householdID string) (*model.InviteToken, error) {
	isOwner, err := s.repo.IsHouseholdOwner(ctx, householdID, userID)
	if err != nil {
		return nil, err
	}
	if !isOwner {
		return nil, ErrForbidden
	}

	// 8-character random uppercase alphanumeric token
	tokenStr := generateShortToken(8)
	now := time.Now().UTC()
	it := &model.InviteToken{
		Token:       tokenStr,
		HouseholdID: householdID,
		CreatedBy:   userID,
		CreatedAt:   now,
		ExpiresAt:   now.Add(24 * time.Hour),
	}

	if err := s.repo.CreateInviteToken(ctx, it); err != nil {
		return nil, err
	}
	return it, nil
}

func (s *Service) AcceptInvite(ctx context.Context, userID, token string) (string, error) {
	householdID, err := s.repo.AcceptInvite(ctx, token, userID)
	if err != nil {
		return "", err
	}

	s.hub.Broadcast(householdID)
	return householdID, nil
}

func (s *Service) ListHouseholds(ctx context.Context, limit, offset int) ([]model.Household, int, error) {
	hhs, err := s.repo.ListHouseholds(ctx, limit, offset)
	if err != nil {
		return nil, 0, err
	}
	count, _ := s.repo.CountHouseholds(ctx)
	return hhs, count, nil
}

func generateShortToken(n int) string {
	const charset = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // omit confusing 0/O, 1/I
	b := make([]byte, n)
	for i := range b {
		b[i] = charset[rand.Intn(len(charset))]
	}
	return string(b)
}
