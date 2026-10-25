package service

import (
	"context"
	"errors"
	"fmt"
	"strings"
	"time"

	"github.com/google/uuid"
	"net.marvinweber.simsli/server/internal/auth"
	"net.marvinweber.simsli/server/internal/model"
	"net.marvinweber.simsli/server/internal/repository"
)

// RequestMagicLink creates a magic link and sends it
func (s *Service) RequestMagicLink(ctx context.Context, email string) (string, error) {
	email = strings.ToLower(strings.TrimSpace(email))
	if email == "" || !strings.Contains(email, "@") {
		return "", errors.New("invalid email address")
	}

	if !s.cfg.IsEmailAllowed(email) {
		return "", ErrEmailNotAllowed
	}

	// If registration is closed, verify the user exists
	if !s.cfg.RegistrationOpen {
		_, err := s.repo.GetUserByEmail(ctx, email)
		if err != nil {
			if errors.Is(err, repository.ErrNotFound) {
				return "", ErrRegistrationClosed
			}
			return "", err
		}
	}

	rawToken, err := auth.GenerateMagicLinkToken()
	if err != nil {
		return "", err
	}

	now := time.Now().UTC()
	ml := &model.MagicLink{
		Token:     rawToken,
		Email:     email,
		CreatedAt: now,
		ExpiresAt: now.Add(15 * time.Minute),
	}

	if err := s.repo.CreateMagicLink(ctx, ml); err != nil {
		return "", fmt.Errorf("failed to save magic link: %w", err)
	}

	// Construct deep link or web verify link
	// The mobile app handles simsli://auth/verify?token=...
	verifyURL := fmt.Sprintf("%s/api/v1/auth/verify?token=%s", s.cfg.PublicURL, rawToken)

	// Send email or log to console
	_ = s.email.SendMagicLink(email, verifyURL)

	return rawToken, nil
}

// VerifyMagicLink validates the token, logs in / registers the user, and issues a JWT token pair
func (s *Service) VerifyMagicLink(ctx context.Context, token string, clientInfo ClientInfo) (*auth.TokenPair, *model.User, error) {
	ml, err := s.repo.GetMagicLink(ctx, token)
	if err != nil {
		return nil, nil, errors.New("invalid or expired magic link")
	}

	if ml.UsedAt != nil {
		return nil, nil, errors.New("magic link has already been used")
	}

	if time.Now().UTC().After(ml.ExpiresAt) {
		return nil, nil, errors.New("magic link has expired")
	}

	if err := s.repo.MarkMagicLinkUsed(ctx, token); err != nil {
		return nil, nil, fmt.Errorf("failed to mark token used: %w", err)
	}

	// Find or create user
	user, err := s.repo.GetUserByEmail(ctx, ml.Email)
	if err != nil {
		if errors.Is(err, repository.ErrNotFound) {
			user = &model.User{
				ID:    uuid.NewString(),
				Email: ml.Email,
			}
			if err := s.repo.CreateUser(ctx, user); err != nil {
				return nil, nil, fmt.Errorf("failed to create user: %w", err)
			}
		} else {
			return nil, nil, err
		}
	}

	tokens, err := s.authMgr.GenerateTokenPair(user.ID, user.Email)
	if err != nil {
		return nil, nil, err
	}

	// Store refresh token hash in DB
	rt := &model.RefreshToken{
		TokenHash: auth.HashToken(tokens.RefreshToken),
		UserID:    user.ID,
		ExpiresAt: time.Now().UTC().Add(30 * 24 * time.Hour),
	}
	if err := s.repo.CreateRefreshToken(ctx, rt); err != nil {
		return nil, nil, fmt.Errorf("failed to save refresh token: %w", err)
	}

	s.touchUserVersion(ctx, user.ID, clientInfo)

	return tokens, user, nil
}

// touchUserVersion records the client-reported app version on the user row.
// Best-effort: usage metrics must never fail or slow down an auth response.
func (s *Service) touchUserVersion(ctx context.Context, userID string, clientInfo ClientInfo) {
	if clientInfo.AppVersion == "" {
		return
	}
	_ = s.repo.TouchUserVersion(ctx, userID, clientInfo.AppVersion)
}

// RefreshTokens rotates refresh tokens and issues a new access token
func (s *Service) RefreshTokens(ctx context.Context, rawRefreshToken string, clientInfo ClientInfo) (*auth.TokenPair, error) {
	tokenHash := auth.HashToken(rawRefreshToken)
	rt, err := s.repo.GetRefreshToken(ctx, tokenHash)
	if err != nil {
		return nil, auth.ErrInvalidToken
	}

	if rt.RevokedAt != nil || time.Now().UTC().After(rt.ExpiresAt) {
		return nil, auth.ErrInvalidToken
	}

	user, err := s.repo.GetUserByID(ctx, rt.UserID)
	if err != nil {
		return nil, auth.ErrInvalidToken
	}

	// Revoke old refresh token
	_ = s.repo.RevokeRefreshToken(ctx, tokenHash)

	newTokens, err := s.authMgr.GenerateTokenPair(user.ID, user.Email)
	if err != nil {
		return nil, err
	}

	// Save new refresh token
	newRT := &model.RefreshToken{
		TokenHash: auth.HashToken(newTokens.RefreshToken),
		UserID:    user.ID,
		ExpiresAt: time.Now().UTC().Add(30 * 24 * time.Hour),
	}
	if err := s.repo.CreateRefreshToken(ctx, newRT); err != nil {
		return nil, err
	}

	s.touchUserVersion(ctx, user.ID, clientInfo)

	return newTokens, nil
}

// RevokeRefreshToken logs out the user session
func (s *Service) RevokeRefreshToken(ctx context.Context, rawRefreshToken string) error {
	tokenHash := auth.HashToken(rawRefreshToken)
	return s.repo.RevokeRefreshToken(ctx, tokenHash)
}

func (s *Service) ListPendingMagicLinks(ctx context.Context) ([]model.MagicLink, error) {
	return s.repo.ListPendingMagicLinks(ctx, 20)
}

func (s *Service) ListUsers(ctx context.Context, limit, offset int) ([]model.User, int, error) {
	users, err := s.repo.ListUsers(ctx, limit, offset)
	if err != nil {
		return nil, 0, err
	}
	count, _ := s.repo.CountUsers(ctx)
	return users, count, nil
}

func (s *Service) AdminCreateUser(ctx context.Context, email string) (*model.User, error) {
	email = strings.ToLower(strings.TrimSpace(email))
	existing, err := s.repo.GetUserByEmail(ctx, email)
	if err == nil && existing != nil {
		return existing, nil
	}

	user := &model.User{
		ID:    uuid.NewString(),
		Email: email,
	}
	if err := s.repo.CreateUser(ctx, user); err != nil {
		return nil, err
	}
	return user, nil
}
