import { sleep } from 'k6';
import { get } from './lib/http.js';
import { ok } from './lib/checks.js';
import { reset, scenario, clearCache, waitForTtl } from './lib/scenario.js';

export const options = {
  scenarios: {
    hot_key: { executor: 'constant-arrival-rate', rate: 120, timeUnit: '1s', duration: '45s', preAllocatedVUs: 80, maxVUs: 150 },
  },
  thresholds: {
    http_req_failed: ['rate<0.03'],
    checks: ['rate==1'],
  },
};

export function setup() {
  reset();
  scenario('10-cache-stampede-protected');
  clearCache();
  ok(get('/api/catalog/pages/1'), 'прогрев страницы каталога');
  waitForTtl(Number(__ENV.STAMPEDE_WAIT_SECONDS || 36));
}

export default function () {
  ok(get('/api/catalog/pages/1'));
  sleep(0.01);
}
