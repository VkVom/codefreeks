/**
 * In-memory sliding-window rate limiter.
 *
 * Single-instance only: state lives in this process, so multiple server
 * replicas do not share counters. Documented in README; a shared store
 * (Redis) would be the drop-in replacement for multi-instance deployments.
 */
interface Bucket {
  hits: number[];
}

const buckets = new Map<string, Bucket>();

export interface RateLimitResult {
  ok: boolean;
  remaining: number;
  retryAfterMs: number;
}

export function rateLimit(key: string, limit: number, windowMs: number): RateLimitResult {
  const now = Date.now();
  const bucket = buckets.get(key) ?? { hits: [] };
  bucket.hits = bucket.hits.filter((t) => now - t < windowMs);

  if (bucket.hits.length >= limit) {
    const oldest = bucket.hits[0] ?? now;
    buckets.set(key, bucket);
    return { ok: false, remaining: 0, retryAfterMs: Math.max(0, oldest + windowMs - now) };
  }

  bucket.hits.push(now);
  buckets.set(key, bucket);
  // Opportunistic cleanup so long-running processes do not grow unbounded.
  if (buckets.size > 10_000) {
    for (const [k, b] of buckets) {
      if (b.hits.every((t) => now - t >= windowMs)) buckets.delete(k);
    }
  }
  return { ok: true, remaining: limit - bucket.hits.length, retryAfterMs: 0 };
}
