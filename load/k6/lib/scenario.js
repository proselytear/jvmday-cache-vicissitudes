import { sleep } from 'k6';
import { post } from './http.js';
import { ok } from './checks.js';

export function reset() {
  ok(post('/api/admin/demo/reset'), 'reset ok');
}

export function seed() {
  ok(post('/api/admin/demo/seed'), 'seed ok');
}

export function scenario(name) {
  ok(post(`/api/admin/demo/scenario/${name}`), `scenario ${name}`);
}

export function clearCache() {
  ok(post('/api/admin/cache/clear'), 'clear cache ok');
}

export function warmCache() {
  ok(post('/api/admin/cache/warm'), 'warm cache ok');
}

export function redisMode(mode) {
  ok(post(`/api/admin/demo/redis-mode?mode=${mode}`), `redis mode ${mode}`);
}

export function invalidationFailure(enabled) {
  ok(post(`/api/admin/demo/invalidation-failure?enabled=${enabled}`), `invalidation failure ${enabled}`);
}

export function waitForTtl(seconds = 35) {
  sleep(seconds);
}

