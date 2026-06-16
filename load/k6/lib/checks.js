import { check } from 'k6';

export function ok(response, label = 'status is 2xx') {
  return check(response, {
    [label]: (r) => r.status >= 200 && r.status < 300,
  });
}

export function status(response, expected, label = `status is ${expected}`) {
  return check(response, {
    [label]: (r) => r.status === expected,
  });
}

export function hasBody(response, label = 'response has body') {
  return check(response, {
    [label]: (r) => Boolean(r.body && r.body.length > 0),
  });
}

