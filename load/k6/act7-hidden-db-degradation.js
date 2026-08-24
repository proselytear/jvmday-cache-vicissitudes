import { check, sleep } from 'k6';
import { Rate } from 'k6/metrics';
import { getFromAppPool, topNProductId } from './lib/http.js';
import { jsonSatisfies, ok } from './lib/checks.js';
import {
  clearCache,
  dbDelay,
  prewarmProductCards,
  reset,
  scenario,
} from './lib/scenario.js';

const KEY_COUNT = Number(__ENV.DB_DEGRADATION_KEY_COUNT || 100);
const RPS = Number(__ENV.DB_DEGRADATION_RPS || 120);
const hiddenProbeVerified = new Rate('hidden_db_probe_verified');

export const options = {
  scenarios: {
    cached_user_traffic: {
      executor: 'constant-arrival-rate',
      rate: RPS,
      timeUnit: '1s',
      duration: __ENV.HIDDEN_PHASE_DURATION || '60s',
      preAllocatedVUs: 80,
      maxVUs: 200,
      exec: 'cachedTraffic',
    },
    hidden_db_probe: {
      executor: 'constant-arrival-rate',
      rate: 1,
      timeUnit: '1s',
      duration: __ENV.HIDDEN_PHASE_DURATION || '60s',
      preAllocatedVUs: 2,
      maxVUs: 10,
      exec: 'hiddenProbe',
    },
    clear_once: {
      executor: 'shared-iterations',
      vus: 1,
      iterations: 1,
      startTime: __ENV.DB_DEGRADATION_CLEAR_AT || '62s',
      exec: 'clearOnce',
    },
    exposed_user_traffic: {
      executor: 'constant-arrival-rate',
      rate: RPS,
      timeUnit: '1s',
      duration: __ENV.EXPOSED_PHASE_DURATION || '45s',
      preAllocatedVUs: 150,
      maxVUs: 350,
      startTime: __ENV.EXPOSED_PHASE_START || '65s',
      exec: 'exposedTraffic',
    },
    exposed_db_probe: {
      executor: 'constant-arrival-rate',
      rate: 1,
      timeUnit: '1s',
      duration: __ENV.EXPOSED_PHASE_DURATION || '45s',
      preAllocatedVUs: 4,
      maxVUs: 20,
      startTime: __ENV.EXPOSED_PHASE_START || '65s',
      exec: 'exposedProbe',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.40'],
    hidden_db_probe_verified: ['rate>0.95'],
  },
};

export function setup() {
  reset();
  scenario('hidden-db-degradation');
  dbDelay('product-card', 0);
  clearCache();
  prewarmProductCards(KEY_COUNT);
  dbDelay('product-card', Number(__ENV.DB_DEGRADATION_DELAY_MS || 600));
}

export function cachedTraffic() {
  ok(getFromAppPool(`/api/products/${topNProductId(KEY_COUNT)}/card`, {
    tags: { demo_phase: 'HIDDEN_BEHIND_WARM_CACHE' },
  }));
  sleep(0.02);
}

export function clearOnce() {
  clearCache();
}

export function exposedTraffic() {
  const response = getFromAppPool(`/api/products/${topNProductId(KEY_COUNT)}/card`, {
    tags: { demo_phase: 'EXPOSED_AFTER_CLEAR' },
  });
  check(response, {
    'запрос выполнен или показал давление на БД': (r) =>
      (r.status >= 200 && r.status < 300) || (r.status >= 500 && r.status < 600),
  });
  sleep(0.02);
}

export function hiddenProbe() {
  const response = getFromAppPool('/api/admin/demo/db-probe', {
    tags: { request_kind: 'direct_db_probe' },
  });
  const succeeded = ok(response, 'прямая проверка БД в скрытой фазе выполнена');
  const delayed = jsonSatisfies(response, 'прямая проверка в скрытой фазе видит задержку БД', (body) =>
    Number(body.durationMs) >= Number(__ENV.DB_DEGRADATION_MIN_PROBE_MS || 400));
  hiddenProbeVerified.add(succeeded && delayed);
  sleep(0.05);
}

export function exposedProbe() {
  const response = getFromAppPool('/api/admin/demo/db-probe', {
    tags: { request_kind: 'direct_db_probe' },
  });
  const completed = check(response, {
    'прямая проверка выполнена или показала давление на БД': (result) =>
      (result.status >= 200 && result.status < 300) || (result.status >= 500 && result.status < 600),
  });
  if (completed && response.status < 300) {
    jsonSatisfies(response, 'прямая проверка после очистки по-прежнему видит задержку БД', (body) =>
      Number(body.durationMs) >= Number(__ENV.DB_DEGRADATION_MIN_PROBE_MS || 400));
  }
  sleep(0.05);
}
