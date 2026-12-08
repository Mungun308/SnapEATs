"use client";
import type { AnalyzeResult, ModelInfo, TimeWindow } from "@/lib/api";
import { EMOTIONS, emo, humanDuration, orderedProbs, pct } from "@/lib/emotions";
import { downloadCsv, downloadJson } from "@/lib/export";
import { cn } from "@/utils";

export type RunTiming = { total_ms: number; processing_ms?: number; duration: number; mock: boolean };

const fmtPct = (v?: number) => (v == null || Number.isNaN(v) ? "—" : `${(v * 100).toFixed(1)}%`);
const fmtNum = (v?: number) => (v == null || Number.isNaN(v) ? "—" : v.toFixed(3));

function Card({ title, children, className }: { title: string; children: React.ReactNode; className?: string }) {
  return (
    <section className={cn("rounded-[14px] border bg-card p-4", className)}>
      <h3 className="mb-2.5 text-[15px] font-semibold">{title}</h3>
      {children}
    </section>
  );
}

function Row({ k, v }: { k: string; v: React.ReactNode }) {
  return (
    <div className="flex justify-between gap-3 text-sm">
      <span className="text-zinc-600 dark:text-zinc-400">{k}</span>
      <b className="text-right font-semibold tabular-nums">{v}</b>
    </div>
  );
}

function OverallCard({ result, fileName }: { result: AnalyzeResult; fileName: string }) {
  const rows = orderedProbs(result.overall.probs);
  const windows: TimeWindow[] = result.windows?.length
    ? result.windows
    : result.segments.map((s) => ({ ...s, confidence: s.probs[s.label] ?? 0 }));
  return (
    <Card title="Нийт дүн">
      <div className="flex h-2.5 gap-0.5 overflow-hidden rounded-full">
        {rows.map(([k, v]) => <span key={k} style={{ width: `${v * 100}%`, background: emo(k).color }} />)}
      </div>
      <div className="mt-4 space-y-2.5">
        {rows.map(([k, v]) => (
          <div key={k} className="flex items-center gap-2 text-[13px]">
            <span className="size-2 rounded-full" style={{ background: emo(k).color }} />
            <span className={cn("flex-1 text-zinc-600 dark:text-zinc-400", k === result.overall.label && "font-semibold text-foreground dark:text-foreground")}>{emo(k).mn}</span>
            <span className="font-medium tabular-nums">{pct(v)}</span>
          </div>
        ))}
      </div>
      <div className="mt-4 flex gap-2 border-t pt-4">
        <button type="button" onClick={() => downloadCsv(windows, fileName)} className="h-10 flex-1 rounded-[10px] border bg-background text-[13px] hover:bg-muted">CSV татах</button>
        <button type="button" onClick={() => downloadJson(result, fileName)} className="h-10 flex-1 rounded-[10px] border bg-background text-[13px] hover:bg-muted">JSON татах</button>
      </div>
    </Card>
  );
}

type SidebarProps = { model: ModelInfo | null; timing: RunTiming | null; analysis?: { result: AnalyzeResult; fileName: string } | null };

export default function ModelSidebar({ model, timing, analysis }: SidebarProps) {
  const live = model && !model.mock;
  const sec = timing ? (timing.processing_ms ?? timing.total_ms) / 1000 : null;
  const speedup = timing && sec ? Math.round(timing.duration / Math.max(sec, 0.001)) : null;
  const m = model?.metrics;
  const bm = model?.benchmark;

  return (
    <aside className="flex w-full flex-[1_1_280px] flex-col gap-4 lg:sticky lg:top-20 lg:max-w-[320px]">
      {analysis && <OverallCard result={analysis.result} fileName={analysis.fileName} />}

      <div className={cn("flex items-center gap-2 rounded-[14px] border px-4 py-3 text-sm",
        live ? "border-emerald-200 bg-emerald-50 dark:border-emerald-900 dark:bg-emerald-950/40" : "border-violet-200 bg-violet-50 dark:border-violet-900 dark:bg-violet-950/40")}>
        <span className={cn("size-2 rounded-full", live ? "bg-emerald-500" : "bg-violet-500")} />
        {model == null ? "Шалгаж байна…" : live ? "Модель ажиллаж байна" : "Жишээ горим — модель салсан."}
      </div>

      <Card title="Моделийн онцлог">
        <p className="text-sm leading-relaxed text-zinc-600 dark:text-zinc-400">
          Ярианы өнгө аяс, чанга сул, хурд зэргээс 4 төрлийн сэтгэл хөдлөлийг таньж, хувьчлан харуулна. 
        </p>
        <div className="mt-3 flex flex-wrap gap-1.5">
          {EMOTIONS.map((e) => (
            <span key={e.key} className="rounded-md px-2 py-0.5 text-xs" style={{ background: e.track, color: e.fg }}>{e.mn}</span>
          ))}
        </div>
      </Card>

      <Card title="Чадамж">
        <div className="space-y-2.5">
          <Row k="Macro-F1 (AR тест)" v={fmtPct(m?.test_macro_f1_ar)} />
          <Row k="UAR (PR тест)" v={fmtPct(m?.test_uar)} />
          <Row k="Сургалтын аудио" v={model?.n_clips != null ? `${model.n_clips}` : "—"} />
        </div>
        <details className="mt-2.5 text-[13px] text-muted-foreground">
          <summary className="cursor-pointer">Судалгааны дэлгэрэнгүй үзүүлэлт</summary>
          <div className="mt-2 space-y-1.5">
            {m?.perclass_f1_ar &&
              EMOTIONS.map((e) => <Row key={e.key} k={`F1 — ${e.mn}`} v={fmtPct(m.perclass_f1_ar?.[e.key])} />)}
            <Row k="Macro-F1 (PR тест)" v={fmtPct(m?.test_macro_f1_pr)} />
            <Row k="KLD (AR тест)" v={fmtNum(m?.test_kld_ar)} />
            <Row k="Шинж" v={model?.features ? `${model.features} (${model.n_features ?? 768})` : "—"} />
            <Row k="Шошго" v={model?.label_type ?? "—"} />
            <Row k="Тестийн аудио" v={model?.n_test ?? "—"} />
            {bm?.s_per_2min_chunk != null && <Row k="2 мин аудио (CPU)" v={`${bm.s_per_2min_chunk} сек`} />}
            <Row k="Хувилбар" v={model?.version ?? "—"} />
            {m?.note && <p className="pt-1 text-[12px] leading-snug">{m.note}</p>}
          </div>
        </details>
      </Card>

      <Card title="Хурд">
        {timing && sec != null ? (
          <>
            <div className="text-[28px] font-semibold tabular-nums">{sec < 10 ? sec.toFixed(1) : Math.round(sec)} сек</div>
            <p className="mt-1 text-[13px] leading-relaxed text-muted-foreground">
              {humanDuration(timing.duration)} үргэлжлэх аудиог шинжлэхэд зарцуулсан хугацаа.
              {speedup && speedup > 1 ? ` Аудионы уртаас ~${speedup} дахин хурдан.` : ""}
              {timing.mock ? " (Жишээ горим — бодит хурд биш.)" : ""}
            </p>
          </>
        ) : (
          <p className="text-sm leading-relaxed text-muted-foreground">Аудио шинжилсний дараа энд харагдана.</p>
        )}
      </Card>
    </aside>
  );
}
