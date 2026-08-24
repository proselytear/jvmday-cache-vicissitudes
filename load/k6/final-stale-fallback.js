import http from 'k6/http';
import { check } from 'k6';
import { Counter } from 'k6/metrics';
import {
  APP_A_URL,
  APP_B_URL,
  BASE_URL,
  USE_APP_POOL,
  getFromAppPool,
} from './lib/http.js';
import { clearCache, dbDelay, reset, scenario } from './lib/scenario.js';
import { ok } from './lib/checks.js';

const staleFallbackServed = new Counter('stale_fallback_served');
const RPS = Number(__ENV.STALE_FALLBACK_RPS || 80);
const KEY_COUNT = Number(__ENV.STALE_FALLBACK_KEY_COUNT || 30);

export const options = {
  scenarios: {
    stale_fallback: {
      executor: 'constant-arrival-rate',
      rate: RPS,
      timeUnit: '1s',
      duration: __ENV.STALE_FALLBACK_DURATION || '8s',
      preAllocatedVUs: 100,
      maxVUs: 250,
    },
  },
  thresholds: {
    checks: ['rate==1'],
    stale_fallback_served: ['count>0'],
    http_req_failed: ['rate<0.01'],
  },
};

export function setup() {
  reset();
  scenario('01-cacheable-happy-path');
  dbDelay('catalog-page', 0);

  const bases = USE_APP_POOL && APP_A_URL && APP_B_URL
    ? [APP_A_URL, APP_B_URL]
    : [BASE_URL];
  bases.forEach((base, instanceIndex) => {
    clearCache();
    for (let page = 1; page <= KEY_COUNT; page += 1) {
      const response = http.get(`${base}/api/catalog/pages/${page}`);
      if (!ok(response, `прогрев страницы ${page}, экземпляр ${instanceIndex + 1}`)) {
        throw new Error(`Не удалось прогреть страницу ${page} на экземпляре ${instanceIndex + 1}`);
      }
    }
  });

  const warmedBefore = Date.now();
  scenario('15-final-reference');
  dbDelay('catalog-page', Number(__ENV.STALE_FALLBACK_DB_DELAY_MS || 400));
  clearCache();
  return { warmedBefore };
}

export default function (data) {
  const page = Math.floor(Math.random() * KEY_COUNT) + 1;
  const response = getFromAppPool(`/api/catalog/pages/${page}`, {
    tags: { demo_phase: 'STALE_FALLBACK' },
  });
  const generatedAt = Date.parse(response.json('generatedAt'));
  staleFallbackServed.add(Number.isFinite(generatedAt) && generatedAt <= data.warmedBefore);
  check(response, {
    'каталог возвращает ответ при ограниченной резервной загрузке': (result) =>
      result.status >= 200 && result.status < 300,
  });
}
