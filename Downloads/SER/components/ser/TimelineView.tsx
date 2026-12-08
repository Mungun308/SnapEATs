"use client";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { ChevronDown, ChevronLeft, ChevronRight, Pause, Play } from "lucide-react";
import { CHUNK_S, LOW_CONF, WINDOW_S, type AnalyzeResult, type TimeWindow } from "@/lib/api";
import { EMOTIONS, emo, mmss, orderedProbs, pct } from "@/lib/emotions";
import { useWaveform } from "@/lib/waveform";
import { cn } from "@/utils";

const PAGE_S = CHUNK_S;                // дэлгэрэнгүй timeline нэг удаад 2 минут харуулна
const BARS_PER_WINDOW = 8;             // 10 секундын цонх бүрт долгионы 8 bar
const BAR_S = WINDOW_S / BARS_PER_WINDOW;
const UNCERTAIN = "#d4d4d8";

const isUnsure = (w: TimeWindow) => w.confidence < LOW_CONF;
const colorOf = (w: TimeWindow) => (isUnsure(w) ? UNCERTAIN : emo(w.label).color);
const nameOf = (w: TimeWindow) => (isUnsure(w) ? "Тодорхойгүй" : emo(w.label).mn);
const range = (a: number, b: number) => `${mmss(a)} – ${mmss(b)}`;

// Хуучин backend 10 секундын цонх буцаадаггүй бол 2 минутын хэсгийг цонх гэж үзнэ
function toWindows(r: AnalyzeResult): TimeWindow[] {
  if (r.windows?.length) return r.windows;
  return r.segments.map((s) => ({ ...s, confidence: s.probs[s.label] ?? 0 }));
}

type Props = { result: AnalyzeResult; audioUrl: string; fileName: string; onReplace: () => void };

export default function TimelineView({ result, audioUrl, fileName, onReplace }: Props) {
  const windows = useMemo(() => toWindows(result), [result]);
  const duration = result.duration || windows[windows.length - 1]?.end || 1;
  const nPages = Math.max(1, Math.ceil(duration / PAGE_S));
  const long = nPages > 1;

  const audio = useRef<HTMLAudioElement>(null);
  const raf = useRef<number>(0);
  const [t, setT] = useState(0);
  const [sel, setSel] = useState(0);
  const [page, setPage] = useState(0);
  const [playing, setPlaying] = useState(false);
  const [lanes, setLanes] = useState(false);
  const [chunksOpen, setChunksOpen] = useState(false);
  const peaks = useWaveform(audioUrl, BAR_S);

  const windowAt = useCallback((time: number) => {
    const i = windows.findIndex((w) => time >= w.start && time < w.end);
    return i < 0 ? windows.length - 1 : i;
  }, [windows]);
  const pageOf = (time: number) => Math.min(nPages - 1, Math.floor(time / PAGE_S));

  // Тоглуулж байх үед заагч, сонгосон цонх, 2 минутын хуудас аудиог дагана
  useEffect(() => {
    if (!playing) return;
    const tick = () => {
      const el = audio.current;
      if (el) {
        setT(el.currentTime);
        setSel(windowAt(el.currentTime));
        setPage(pageOf(el.currentTime));
      }
      raf.current = requestAnimationFrame(tick);
    };
    raf.current = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf.current);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [playing, windowAt]);

  useEffect(() => () => audio.current?.pause(), []);

  function seek(time: number) {
    const el = audio.current;
    if (el) el.currentTime = time;
    setT(time);
  }

  function pick(i: number) {
    setSel(i);
    setPage(pageOf(windows[i].start));
    seek(windows[i].start);
  }

  function goPage(p: number) {
    if (p < 0 || p >= nPages) return;
    setPage(p);
    const i = windows.findIndex((w) => w.start >= p * PAGE_S);
    if (i >= 0) { setSel(i); seek(windows[i].start); }
  }

  function togglePlay() {
    const el = audio.current;
    if (!el) return;
    if (playing) el.pause();
    else el.play().catch(() => setPlaying(false));
  }

  // Одоогийн 2 минутын хуудас
  const p0 = page * PAGE_S;
  const p1 = Math.min(duration, p0 + PAGE_S);
  const pageWins = windows.map((w, i) => ({ w, i })).filter(({ w }) => w.start >= p0 && w.start < p1);
  const headIn = t >= p0 && t <= p1;
  const tickStep = p1 - p0 >= 60 ? 30 : 10;
  const ticks = Array.from({ length: Math.floor((p1 - p0 - 1) / tickStep) + 1 }, (_, k) => k * tickStep);
  const ovStep = [60, 120, 300, 600, 900].find((s) => duration / s <= 8) ?? 1200;
  const ovTicks = Array.from({ length: Math.floor((duration - 1) / ovStep) + 1 }, (_, k) => k * ovStep);

  const bars = (w: TimeWindow) => {
    const a = Math.floor(w.start / BAR_S), b = Math.max(a + 1, Math.ceil(w.end / BAR_S));
    return Array.from({ length: b - a }, (_, k) => {
      const v = peaks?.[a + k];
      return v == null ? 0.55 + 0.35 * Math.abs(Math.sin((a + k) * 0.9)) : 0.12 + 0.88 * v;
    });
  };

  const cur = windows[sel] ?? windows[0];
  const caption = "Тухайн өнгө нь 10 секундын хэсэг бүрт давамгай илэрсэн сэтгэл хөдлөл."
    + (long ? " Тоглуулах үед дараагийн 2 минут руу автоматаар шилжинэ." : "");

  return (
    <div className="flex flex-col gap-6">
      <audio ref={audio} src={audioUrl} preload="metadata" className="hidden"
        onPlay={() => setPlaying(true)} onPause={() => setPlaying(false)} onEnded={() => setPlaying(false)} />

      <section className="rounded-2xl border bg-card p-6">
        <div className="flex flex-wrap items-center gap-4">
          <button type="button" onClick={togglePlay} aria-label={playing ? "Зогсоох" : "Тоглуулах"}
            className="flex size-11 shrink-0 items-center justify-center rounded-full bg-foreground text-background hover:opacity-90">
            {playing ? <Pause className="size-4 fill-current" /> : <Play className="size-4 fill-current" />}
          </button>
          <div className="min-w-[200px] flex-1">
            <div className="truncate text-base font-semibold">{fileName}</div>
            <div className="mt-0.5 text-[13px] text-muted-foreground">
              {mmss(duration)} · {windows.length} хэсэг ({WINDOW_S} сек тутам)
            </div>
          </div>
          <div className="text-sm tabular-nums text-muted-foreground">{mmss(t)} / {mmss(duration)}</div>
          <button type="button" onClick={onReplace} className="h-10 rounded-[10px] border bg-background px-3.5 text-sm hover:bg-muted">
            Өөр файл оруулах
          </button>
        </div>

        <div className="my-5 h-px bg-border" />

        {long && (
          <>
            <div className="mb-2 flex flex-wrap items-baseline justify-between gap-2">
              <span className="text-[13px] font-medium">Бүх бичлэг</span>
              <span className="text-xs text-muted-foreground">Хэсэг дээр дарж тухайн 2 минут руу шилжинэ</span>
            </div>
            <div className="relative flex h-5 gap-px">
              {windows.map((w, i) => (
                <button key={i} type="button" onClick={() => pick(i)} aria-label={`${range(w.start, w.end)}: ${nameOf(w)}`}
                  className="min-w-0 rounded-[2px]" style={{ flexGrow: w.end - w.start, flexBasis: 0, background: colorOf(w) }} />
              ))}
              <div aria-hidden className="pointer-events-none absolute -inset-y-1 rounded-md border-2 border-foreground"
                style={{ left: `${(p0 / duration) * 100}%`, width: `${((p1 - p0) / duration) * 100}%` }} />
            </div>
            <div className="relative mt-2 h-4 text-[11px] tabular-nums text-muted-foreground">
              {ovTicks.map((s) => <span key={s} className="absolute" style={{ left: `${(s / duration) * 100}%` }}>{mmss(s)}</span>)}
            </div>

            <div className="mb-3 mt-5 flex flex-wrap items-center gap-3">
              <div className="flex items-center gap-1">
                <button type="button" onClick={() => goPage(page - 1)} disabled={page === 0} aria-label="Өмнөх 2 минут"
                  className="flex size-9 items-center justify-center rounded-[10px] border bg-background hover:bg-muted disabled:opacity-35">
                  <ChevronLeft className="size-4" />
                </button>
                <button type="button" onClick={() => goPage(page + 1)} disabled={page === nPages - 1} aria-label="Дараагийн 2 минут"
                  className="flex size-9 items-center justify-center rounded-[10px] border bg-background hover:bg-muted disabled:opacity-35">
                  <ChevronRight className="size-4" />
                </button>
              </div>
              <span className="text-[15px] font-semibold tabular-nums">{range(p0, p1)}</span>
              <span className="text-[13px] text-muted-foreground">{page + 1} / {nPages} хэсэг</span>
            </div>
          </>
        )}

        <div className="mb-3 flex flex-wrap items-center gap-x-5 gap-y-2">
          {EMOTIONS.map((e) => (
            <span key={e.key} className="inline-flex items-center gap-1.5 text-[13px] text-muted-foreground">
              <span className="size-2.5 rounded-full" style={{ background: e.color }} />{e.mn}
            </span>
          ))}
          <span className="inline-flex items-center gap-1.5 text-[13px] text-muted-foreground">
            <span className="size-2.5 rounded-full" style={{ background: UNCERTAIN }} />Тодорхойгүй
          </span>
        </div>

        <div className="relative">
          <div className="flex h-24 items-center gap-0.5">
            {pageWins.map(({ w, i }) => (
              <div key={i} className="flex h-full min-w-0 items-center gap-0.5" style={{ flexGrow: w.end - w.start, flexBasis: 0 }}>
                {bars(w).map((h, k) => (
                  <button key={k} type="button" onClick={() => pick(i)} tabIndex={k === 0 ? 0 : -1}
                    aria-label={k === 0 ? `${range(w.start, w.end)}: ${nameOf(w)} ${pct(w.confidence)}` : undefined}
                    aria-hidden={k === 0 ? undefined : true}
                    className="min-w-0 flex-1 rounded-[2px] transition-opacity hover:!opacity-100"
                    style={{ height: `${h * 100}%`, background: colorOf(w), opacity: i === sel ? 1 : 0.55 }} />
                ))}
              </div>
            ))}
          </div>
          {headIn && (
            <div aria-hidden className="pointer-events-none absolute -inset-y-1 w-0.5 rounded-full bg-foreground"
              style={{ left: `${((t - p0) / (p1 - p0)) * 100}%` }} />
          )}
        </div>
        <div className="relative mt-2.5 h-[18px] text-xs tabular-nums text-muted-foreground">
          {ticks.map((s) => <span key={s} className="absolute" style={{ left: `${(s / (p1 - p0)) * 100}%` }}>{mmss(p0 + s)}</span>)}
        </div>

        {lanes && (
          <div className="mt-4 flex flex-col gap-1.5">
            {EMOTIONS.map((e) => (
              <div key={e.key} className="flex items-center gap-3">
                <span className="w-40 shrink-0 text-[13px] text-muted-foreground">{e.mn}</span>
                <div className="flex h-3.5 min-w-0 flex-1 gap-0.5">
                  {pageWins.map(({ w, i }) => (
                    <span key={i} className="rounded-[2px]"
                      style={{ flexGrow: w.end - w.start, flexBasis: 0, background: e.color, opacity: 0.08 + (w.probs[e.key] ?? 0) * 0.92 }} />
                  ))}
                </div>
              </div>
            ))}
          </div>
        )}

        <div className="mt-4 flex flex-wrap items-center gap-x-4 gap-y-2">
          <span className="min-w-[260px] flex-1 text-xs text-muted-foreground">{caption}</span>
          <button type="button" onClick={() => setLanes(!lanes)} className="min-h-11 text-[13px] font-medium text-[#2557c7] hover:underline dark:text-[#7aa2ff]">
            {lanes ? "Магадлалын дэлгэрэнгүйг нуух" : "Сэтгэл хөдлөл тус бүрээр харах"}
          </button>
        </div>
      </section>

      {long && (
        <section className="rounded-2xl border bg-card px-6 py-3">
          <button type="button" onClick={() => setChunksOpen(!chunksOpen)} aria-expanded={chunksOpen}
            className="flex min-h-11 w-full items-center gap-3 text-left">
            <span className="text-base font-semibold">2 минутын хэсэг тус бүрийн дүн</span>
            <span className="text-[13px] text-muted-foreground">{result.segments.length} хэсэг</span>
            <ChevronDown className={cn("ml-auto size-4 transition-transform", chunksOpen && "rotate-180")} />
          </button>
          {chunksOpen && (
            <div className="mb-3 mt-3 flex flex-col gap-1">
              {result.segments.map((s, c) => {
                const e = emo(s.label);
                return (
                  <button key={c} type="button" onClick={() => goPage(c)}
                    className={cn("grid min-h-11 w-full grid-cols-[110px_minmax(0,1fr)] items-center gap-4 rounded-[10px] px-3 text-left sm:grid-cols-[110px_minmax(0,1fr)_220px]",
                      c === page ? "bg-muted" : "hover:bg-muted/50")}>
                    <span className={cn("text-[13px] tabular-nums", c === page && "font-semibold")}>{range(s.start, s.end)}</span>
                    <span className="flex h-3.5 gap-0.5 overflow-hidden rounded-full">
                      {orderedProbs(s.probs).map(([k, v]) => <span key={k} style={{ width: `${v * 100}%`, background: emo(k).color }} />)}
                    </span>
                    <span className="hidden items-center gap-2 text-[13px] sm:flex">
                      <span className="size-2 rounded-full" style={{ background: e.color }} />
                      <span className="flex-1 text-muted-foreground">{e.mn}</span>
                      <span className="font-medium tabular-nums">{pct(s.probs[s.label] ?? 0)}</span>
                    </span>
                  </button>
                );
              })}
            </div>
          )}
        </section>
      )}

      {cur && (
        <section className="rounded-2xl border bg-card p-6">
          <div className="text-[13px] tabular-nums text-muted-foreground">Сонгосон хэсэг · {range(cur.start, cur.end)}</div>
          <div className="mb-5 mt-2 flex items-center gap-2.5">
            <span className="size-3 rounded-full" style={{ background: colorOf(cur) }} />
            <h2 className="text-xl font-semibold">{nameOf(cur)}</h2>
            <span className="ml-auto text-xl font-semibold tabular-nums">{pct(cur.confidence)}</span>
          </div>
          <div className="grid gap-x-8 gap-y-3.5 sm:grid-cols-2">
            {orderedProbs(cur.probs).map(([k, v]) => (
              <div key={k}>
                <div className="mb-1.5 flex justify-between text-[13px]">
                  <span className="text-muted-foreground">{emo(k).mn}</span>
                  <span className="font-medium tabular-nums">{pct(v)}</span>
                </div>
                <div className="h-1.5 rounded-full bg-muted">
                  <div className="h-1.5 rounded-full" style={{ width: `${v * 100}%`, background: emo(k).color }} />
                </div>
              </div>
            ))}
          </div>
        </section>
      )}
    </div>
  );
}
