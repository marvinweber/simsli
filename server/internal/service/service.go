package service

import (
	"errors"

	"net.marvinweber.simsli/server/internal/auth"
	"net.marvinweber.simsli/server/internal/config"
	"net.marvinweber.simsli/server/internal/model"
	"net.marvinweber.simsli/server/internal/realtime"
	"net.marvinweber.simsli/server/internal/repository"
)

var (
	ErrUnauthorized       = errors.New("unauthorized")
	ErrForbidden          = errors.New("forbidden")
	ErrRegistrationClosed = errors.New("registration is closed on this server")
	ErrEmailNotAllowed    = errors.New("email address is not allowed on this server")
)

// ClientInfo carries the client-reported app version (X-Simsli-App-Version
// header) used for aggregate usage metrics. It is not device-level tracking:
// the value lands on the user row, throttled to at most one write per hour.
type ClientInfo struct {
	AppVersion string
}

type Service struct {
	repo    *repository.Repository
	authMgr *auth.Manager
	hub     *realtime.Hub
	cfg     *config.Config
	email   EmailSender
	billing BillingService
}

func NewService(
	repo *repository.Repository,
	authMgr *auth.Manager,
	hub *realtime.Hub,
	cfg *config.Config,
	email EmailSender,
	billing BillingService,
) *Service {
	return &Service{
		repo:    repo,
		authMgr: authMgr,
		hub:     hub,
		cfg:     cfg,
		email:   email,
		billing: billing,
	}
}

func (s *Service) GetServerInfo() model.ServerInfo {
	return model.ServerInfo{
		ServerMode:       s.cfg.ServerMode,
		DatabaseDriver:   s.repo.GetDatabaseDriver(),
		RegistrationOpen: s.cfg.RegistrationOpen,
		BillingEnabled:   s.billing.IsBillingEnabled(),
		Version:          s.cfg.Version,
		APIVersion:       s.cfg.APIVersion,
		MinAppVersion:    s.cfg.MinAppVersion,
		DebugMode:        s.cfg.Debug,
	}
}
