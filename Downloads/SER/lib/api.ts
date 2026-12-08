// Backend-тэй харилцах цорын ганц газар. API-ийн гэрээ (contract) энд тодорхойлогдоно.
// Backend асаагүй / модель залгаагүй үед mock хариу буцааж, интерфэйс бүрэн ажиллана.

import { EMOTIONS } from "./emotions";

export const API_URL = (process.env.NEXT_PUBLIC_API_URL ?? "http://127.0.0.1:8000").replace(/\/$/, "");

export const CHUNK_S = 120;          // хэсгийн урт (сек)
export const MIN_DURATION_S = 1.5;
export const MAX_DURATION_S = 30 * 60;
export const MAX_FILE_MB = 50;
export const WINDOW_S = 10;          // timeline-ийн цонхны урт (сек)
export const LOW_CONF = 0.4;         // үүнээс бага итгэлтэй цонхыг "Тодорхойгүй" гэж харуулна

export type Probs = Record<string, number>;

export type Segment = { start: number; end: number; label: string; probs: Probs };

// 10 секундын цонхны таамаглал (timeline)
export type TimeWindow = Segment & { confidence: number };

export type AnalyzeResult = {
  duration: number; // секунд
  overall: { label: string; probs: Probs };
  segments: Segment[]; // 2 минутын хэсгүүд (2 минутаас богино аудиод 1 хэсэг)
  windows?: TimeWindow[];  // 10 секундын цонх бүрийн таамаглал (хуучин backend-д байхгүй байж болно)
  window_s?: number;
  timing?: { processing_ms: number; rtf?: number };
  model: { version: string };
  mock?: boolean;
};

export type ModelMetrics = {
  test_uar?: number;           // UAR, PR тест (санал тэнцээгүй)
  test_macro_f1_ar?: number;   // macro-F1, AR тест (бүх санал)
  test_macro_f1_pr?: number;
  test_kld_ar?: number;
  perclass_f1_ar?: Record<string, number>;
  note?: string;
};

export type ModelBenchmark = {
  device?: string;
  encoder_params_m?: number;
  ms_per_clip?: number;
  rtf?: number;
  s_per_2min_chunk?: number;
};

export type ModelInfo = {
  name: string;
  version: string;
  classes: string[];
  features?: string;
  n_features?: number;
  label_type?: string;
  n_clips?: number;
  n_test?: number;
  dataset?: string;
  trained_on?: string;
  sr?: number;
  window_s?: number;
  metrics?: ModelMetrics;
  benchmark?: ModelBenchmark;
  chunk_s?: number;
  min_duration_s?: number;
  max_duration_s?: number;
  mock?: boolean;
};

const MOCK_MODEL: ModelInfo = {
  name: "Whisper-small + логистик регресс (soft label)",
  version: "жишээ",
  classes: EMOTIONS.map((e) => e.key),
  features: "Whisper-small энкодер",
  n_features: 768,
  label_type: "soft",
  chunk_s: CHUNK_S,
  min_duration_s: MIN_DURATION_S,
  max_duration_s: MAX_DURATION_S,
  mock: true,
};

async function withTimeout(input: string, init: RequestInit = {}, ms = 300000) {
  const ctl = new AbortController();
  const t = setTimeout(() => ctl.abort(), ms);
  try {
    return await fetch(input, { ...init, signal: ctl.signal });
  } finally {
    clearTimeout(t);
  }
}

export async function getModel(): Promise<ModelInfo> {
  try {
    const r = await withTimeout(`${API_URL}/v1/model`, {}, 4000);
    if (!r.ok) throw new Error(String(r.status));
    return (await r.json()) as ModelInfo;
  } catch {
    return MOCK_MODEL;
  }
}

export class UserError extends Error {}

// Анхны файлыг шууд илгээнэ (backend өөрөө 16 kHz mono болгоно) — урт файлыг браузерт задлахгүй
export async function analyze(file: Blob, durationHint: number | null): Promise<{ data: AnalyzeResult; total_ms: number }> {
  const t0 = performance.now();
  let r: Response;
  try {
    const fd = new FormData();
    fd.append("file", file, (file as File).name ?? "audio");
    r = await withTimeout(`${API_URL}/v1/analyze`, { method: "POST", body: fd });
  } catch {
    // Backend байхгүй → жишээ хариу
    const data = mockAnalyze(durationHint ?? 60, file.size);
    const ms = 120 + Math.random() * 80;
    data.timing = { processing_ms: Math.round(ms), rtf: ms / 1000 / data.duration };
    return { data, total_ms: ms + 10 };
  }
  if (!r.ok) {
    const detail = (await r.json().catch(() => ({})))?.detail;
    if ([400, 413, 422].includes(r.status)) throw new UserError(detail ?? `Алдаа (${r.status})`);
    throw new Error(detail ?? `HTTP ${r.status}`);
  }
  const data = (await r.json()) as AnalyzeResult;
  return { data, total_ms: performance.now() - t0 };
}

// ---------------- Mock ----------------
// Файлын хэмжээнээс хамаарсан тогтвортой (давтагдах) жишээ тархалт. ЗӨВХӨН интерфэйсийг харуулах зориулалттай.
function rng(seed: number) {
  let s = seed % 2147483647 || 1;
  return () => (s = (s * 16807) % 2147483647) / 2147483647;
}

export function mockAnalyze(duration: number, seed = 1): AnalyzeResult {
  const rand = rng(Math.floor(seed) + 7);
  // Цонх бүрийн logit-ыг аажуу өөрчлөгдөх санамсаргүй алхмаар үүсгэнэ (timeline-д бодит мэт харагдана)
  const nw = Math.max(1, Math.ceil(duration / WINDOW_S));
  let z: number[] = EMOTIONS.map((_, j) => (j === 0 ? 1.2 : 0));
  const windows: TimeWindow[] = Array.from({ length: nw }, (_, i) => {
    z = z.map((v, j) => 0.8 * v + 0.2 * ((j === 0 ? 0.5 : 0) + rand() * 5));
    const m = Math.max(...z);
    const e = z.map((v) => Math.exp(2 * (v - m)));
    const s = e.reduce((a, b) => a + b, 0);
    const probs = Object.fromEntries(EMOTIONS.map((em, j) => [em.key, e[j] / s]));
    const start = i * WINDOW_S, end = Math.min(duration, (i + 1) * WINDOW_S);
    const label = argmax(probs);
    return { start, end: +end.toFixed(2), label, confidence: probs[label], probs };
  });
  const n = Math.max(1, Math.ceil(duration / CHUNK_S));
  const segments: Segment[] = Array.from({ length: n }, (_, i) => {
    const start = i * CHUNK_S, end = Math.min(duration, (i + 1) * CHUNK_S);
    const probs = weighted(windows.filter((w) => w.start >= start && w.start < end));
    return { start, end: +end.toFixed(2), label: argmax(probs), probs };
  });
  const overall = weighted(segments);
  return { duration: +duration.toFixed(2), overall: { label: argmax(overall), probs: overall }, segments, windows,
    window_s: WINDOW_S, model: { version: "жишээ" }, mock: true };
}

export const argmax = (p: Probs) => Object.entries(p).sort((a, b) => b[1] - a[1])[0][0];

// Ерөнхий = хэсгүүдийн урт харгалзсан дундаж (backend-тэй ижил)
export function weighted(segs: Segment[]): Probs {
  const total = segs.reduce((a, s) => a + (s.end - s.start), 0) || 1;
  const out: Probs = {};
  for (const s of segs) for (const [k, v] of Object.entries(s.probs)) out[k] = (out[k] ?? 0) + (v * (s.end - s.start)) / total;
  return out;
}
