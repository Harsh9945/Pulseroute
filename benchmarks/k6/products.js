import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter, Trend } from 'k6/metrics';

const servedBy = new Counter('pulseroute_client_requests_by_instance');
const requestLatency = new Trend('pulseroute_client_latency_ms', true);
const baseUrl = __ENV.BASE_URL || 'http://localhost:8080';
const adminKey = __ENV.PULSEROUTE_ADMIN_KEY || '';
const algorithm = __ENV.ALGORITHM || '';
const rate = Number(__ENV.ERROR_RATE || 0);
const scenario = __ENV.SCENARIO || 'S1';

export const options = {
  scenarios: {
    products: {
      executor: 'constant-vus',
      vus: Number(__ENV.VUS || 20),
      duration: __ENV.DURATION || '120s',
      gracefulStop: '10s',
    },
  },
  thresholds: {
    http_req_failed: [`rate<${rate || 0.02}`],
    http_req_duration: ['p(95)<2500'],
  },
};

export function setup() {
  if (algorithm) {
    const headers = { 'X-Admin-Key': adminKey, 'Content-Type': 'application/json' };
    const reset = http.post(`${baseUrl}/admin/lb/PRODUCT-SERVICE/reset`, null, { headers });
    if (reset.status !== 204) throw new Error(`Stats reset failed: HTTP ${reset.status}`);
    const change = http.put(`${baseUrl}/admin/lb/PRODUCT-SERVICE/algorithm`, JSON.stringify({ algorithm }), { headers });
    if (change.status !== 200) throw new Error(`Algorithm switch failed: HTTP ${change.status} ${change.body}`);
  }
  const chaosUrl = __ENV.CHAOS_URL || '';
  if (chaosUrl) {
    const headers = { 'X-Admin-Key': adminKey };
    http.post(`${chaosUrl}/chaos/latency?ms=${Number(__ENV.CHAOS_LATENCY_MS || 0)}`, null, { headers });
    http.post(`${chaosUrl}/chaos/error-rate?pct=${Number(__ENV.CHAOS_ERROR_PCT || 0)}`, null, { headers });
  }
  return { startedAt: new Date().toISOString() };
}

export default function () {
  const paths = scenario === 'S2'
    ? ['/api/products?page=0&size=20', '/api/products/search?q=product%202', '/api/products/42']
    : ['/api/products?page=0&size=20'];
  const path = paths[Math.floor(Math.random() * paths.length)];
  const response = http.get(`${baseUrl}${path}`, { tags: { endpoint: path.split('?')[0] } });
  check(response, { 'product request returns 200': (r) => r.status === 200 });
  requestLatency.add(response.timings.duration);
  servedBy.add(1, { instance: response.headers['X-Served-By'] || 'unknown', algorithm: response.headers['X-Algorithm'] || 'unknown' });
  sleep(0.05);
}

export function teardown() {
  const chaosUrl = __ENV.CHAOS_URL || '';
  if (chaosUrl) http.post(`${chaosUrl}/chaos/reset`, null, { headers: { 'X-Admin-Key': adminKey } });
}

export function handleSummary(data) {
  const report = {
    startedAt: data.state.testRunDurationMs ? new Date(Date.now() - data.state.testRunDurationMs).toISOString() : null,
    durationMs: data.state.testRunDurationMs,
    metrics: data.metrics,
  };
  return { [__ENV.SUMMARY_FILE || 'summary.json']: JSON.stringify(report, null, 2) };
}
