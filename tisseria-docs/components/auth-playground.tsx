'use client';

import { useState } from 'react';

type Scenario = {
  id: string;
  label: string;
  method: string;
  path: string;
  status: number;
  response: unknown;
};

const scenarios: Scenario[] = [
  {
    id: 'authenticated',
    label: 'Authenticated',
    method: 'POST',
    path: '/auth/login',
    status: 200,
    response: {
      status: 'AUTHENTICATED',
      tokenType: 'Bearer',
      expiresIn: 3600,
      accessToken: 'example-access-token',
    },
  },
  {
    id: 'challenge',
    label: 'Challenge',
    method: 'POST',
    path: '/auth/login',
    status: 200,
    response: {
      status: 'CHALLENGE_REQUIRED',
      challenge: { id: 'chal_example', type: 'TOTP_MFA_REQUIRED' },
    },
  },
  {
    id: 'expired',
    label: 'Expired challenge',
    method: 'POST',
    path: '/auth/login/challenges/chal_example/respond',
    status: 410,
    response: { title: 'Challenge expired or already used' },
  },
  {
    id: 'invalid',
    label: 'Invalid credentials',
    method: 'POST',
    path: '/auth/login',
    status: 401,
    response: { title: 'Invalid credentials' },
  },
  {
    id: 'limited',
    label: 'Too many attempts',
    method: 'POST',
    path: '/auth/login',
    status: 429,
    response: { title: 'Too many attempts' },
  },
  {
    id: 'refresh',
    label: 'Refresh',
    method: 'POST',
    path: '/auth/refresh',
    status: 200,
    response: {
      accessToken: 'example-access-token',
      tokenType: 'Bearer',
      expiresIn: 3600,
    },
  },
  {
    id: 'logout',
    label: 'Logout',
    method: 'POST',
    path: '/auth/logout',
    status: 204,
    response: {},
  },
];

export function AuthPlayground() {
  const [current, setCurrent] = useState(scenarios[0]);

  return (
    <section className="sim">
      <header className="sim-bar">
        <div className="flex items-center gap-2">
          <h2 className="sim-title">Login</h2>
          <span className="sim-badge">Simulation</span>
        </div>
        <button type="button" className="sim-reset" onClick={() => setCurrent(scenarios[0])}>
          Reset
        </button>
      </header>
      <div className="sim-choices">
        {scenarios.map((scenario) => (
          <button
            key={scenario.id}
            type="button"
            aria-pressed={scenario.id === current.id}
            className="sim-choice"
            onClick={() => setCurrent(scenario)}
          >
            {scenario.label}
          </button>
        ))}
      </div>
      <div className="sim-grid">
        <pre className="sim-request">
          <span className="sim-method">{current.method}</span> {current.path}
        </pre>
        <pre className="sim-response">
          <span className="sim-status">{current.status}</span>
          {JSON.stringify(current.response, null, 2)}
        </pre>
      </div>
    </section>
  );
}
