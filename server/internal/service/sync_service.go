package service

import (
	"context"
	"time"

	"net.marvinweber.simsli/server/internal/model"
)

func (s *Service) GetDeltas(ctx context.Context, userID, householdID string, since time.Time) (*model.DeltaResponse, error) {
	isMember, err := s.repo.IsHouseholdMember(ctx, householdID, userID)
	if err != nil {
		return nil, err
	}
	if !isMember {
		return nil, ErrForbidden
	}

	return s.repo.GetDeltas(ctx, householdID, since)
}

func (s *Service) Flush(ctx context.Context, userID string, req *model.FlushRequest, senderDeviceID ...string) error {
	isMember, err := s.repo.IsHouseholdMember(ctx, req.HouseholdID, userID)
	if err != nil {
		return err
	}
	if !isMember {
		return ErrForbidden
	}

	// Household edits (rename, icon) are owner-only
	if req.Household != nil {
		isOwner, err := s.repo.IsHouseholdOwner(ctx, req.HouseholdID, userID)
		if err != nil {
			return err
		}
		if !isOwner {
			return ErrForbidden
		}
	}

	// Apply mutations
	if err := s.repo.Flush(ctx, req); err != nil {
		return err
	}

	// Trigger real-time broadcast to all connected devices in this household (excluding sender)
	if len(senderDeviceID) > 0 && senderDeviceID[0] != "" && senderDeviceID[0] != "-" {
		s.hub.Broadcast(req.HouseholdID, senderDeviceID[0])
	} else {
		s.hub.Broadcast(req.HouseholdID)
	}
	return nil
}
