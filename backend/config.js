module.exports = Object.freeze({
  maxCodeBytes: 64 * 1024,
  maxStdinBytes: 16 * 1024,
  maxRequestBytes: 100 * 1024,
  compileTimeoutMs: 10_000,
  runTimeoutMs: 5_000,
  maxOutputBytes: 64 * 1024,
  maxMemoryMb: 256,
  maxProcesses: 64,
  maxFileSizeBytes: 10 * 1024 * 1024,
  maxCpuSeconds: 5,
  maxCoreDumpBytes: 0,
  maxConcurrentRuns: 3,
  maxRunsPerMinute: 10,
  rateLimitWindowMs: 60_000,
  maxRateLimitBuckets: 1_000
});
