// Use only with a fresh, disposable database seeded by V9000.
import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter, Trend } from 'k6/metrics';

const base = __ENV.BASE_URL;
const runId = __ENV.RUN_ID;
if (!base || !runId || __ENV.DISPOSABLE_LAB !== 'yes') {
  throw new Error('Set BASE_URL, a unique RUN_ID and DISPOSABLE_LAB=yes for an isolated lab');
}

const queryLatency = new Trend('inventory_200_ms', true);
const reserveLatency = new Trend('reservation_201_ms', true);
const querySuccess = new Counter('inventory_200_count');
const reserveSuccess = new Counter('reservation_201_count');

export const options = {
  summaryTrendStats: ['med', 'p(95)', 'max'],
  scenarios: {
    queries: { executor: 'shared-iterations', vus: 1, iterations: 30, maxDuration: '20s', exec: 'query' },
    commands: {
      executor: 'shared-iterations', vus: 1, iterations: 30, startTime: '21s', maxDuration: '20s', exec: 'reserve',
    },
  },
  thresholds: {
    inventory_200_count: ['count==30'],
    inventory_200_ms: ['p(95)<200'],
    reservation_201_count: ['count==30'],
    reservation_201_ms: ['p(95)<400'],
    'checks{operation:query}': ['rate==1'],
    'checks{operation:reserve}': ['rate==1'],
  },
};

export function query() {
  const response = http.get(`${base}/api/v1/inventory?sku=SKU-1001&location=BOD-UIO&size=10`, {
    headers: { 'X-Api-Key': __ENV.OPS_KEY || 'dev-ops-key' },
  });
  if (check(response, { 'query returned 200': (result) => result.status === 200 }, { operation: 'query' })) {
    queryLatency.add(response.timings.duration);
    querySuccess.add(1);
  }
  sleep(0.2);
}

export function reserve() {
  const response = http.post(`${base}/api/v1/reservations`,
    JSON.stringify({ sku: 'SKU-1001', location: 'BOD-UIO', quantity: 1, destination: 'PERF' }),
    {
      headers: {
        'X-Api-Key': __ENV.FULFILLMENT_KEY || 'dev-fulfillment-key',
        'Idempotency-Key': `perf-${runId}-${__ITER}`,
        'Content-Type': 'application/json',
      },
    });
  if (check(response, { 'reservation returned 201': (result) => result.status === 201 }, { operation: 'reserve' })) {
    reserveLatency.add(response.timings.duration);
    reserveSuccess.add(1);
  }
  sleep(0.2);
}
