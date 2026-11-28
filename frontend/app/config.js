// Deployment settings, replaced per environment at deploy time (no secrets here).
//   apiBase: API origin ('' = same origin, e.g. behind the dev server or a load balancer)
//   auth:    'dev' = local sign-in via POST /api/dev/token (local profile only)
//            'identity-platform' = Google Identity Platform (production; provider wiring pending)
window.VENUEOPS_CONFIG = { apiBase: '', auth: 'dev' };
