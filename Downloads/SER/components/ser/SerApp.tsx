"use client";
import { useCallback, useEffect, useRef, useState } from "react";
import { toast } from "sonner";
import { analyze, getModel, MAX_DURATION_S, MIN_DURATION_S, UserError, type AnalyzeResult, type ModelInfo } from "@/lib/api";
import { getDuration } from "@/lib/media";
import { humanDuration } from "@/lib/emotions";
import Header, { type Tab } from "./Header";
import InputPanel from "./InputPanel";
import HomeIntro from "./HomeIntro";
import ResultPanel from "./ResultPanel";
import ModelSidebar, { type RunTiming } from "./ModelSidebar";
import ApiDocs from "./ApiDocs";

export type Analysis = { result: AnalyzeResult; audioUrl: string; fileName: string };

export default function SerApp() {
  const [tab, setTab] = useState<Tab>("analyze");
  const [model, setModel] = useState<ModelInfo | null>(null);
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState<string | null>(null);
  const [analysis, setAnalysis] = useState<Analysis | null>(null);
  const [timing, setTiming] = useState<RunTiming | null>(null);
  const prevUrl = useRef<string | null>(null);

  useEffect(() => { getModel().then(setModel); }, []);

  const minDur = model?.min_duration_s ?? MIN_DURATION_S;
  const maxDur = model?.max_duration_s ?? MAX_DURATION_S;

  const run = useCallback(async (file: File) => {
    setBusy(true); setErr(null);
    try {
      const dur = await getDuration(file);
      if (dur != null && dur < minDur) throw new UserError(`Аудио хэт богино байна (${dur.toFixed(1)} сек). Хамгийн багадаа ${minDur} секунд байх ёстой.`);
      if (dur != null && dur > maxDur) throw new UserError(`Аудио хэт урт байна (${humanDuration(dur)}). ${humanDuration(maxDur)}-ээс богино файл оруулна уу.`);
      const { data, total_ms } = await analyze(file, dur);
      if (prevUrl.current) URL.revokeObjectURL(prevUrl.current);
      const audioUrl = URL.createObjectURL(file);
      prevUrl.current = audioUrl;
      setAnalysis({ result: data, audioUrl, fileName: file.name });
      setTiming({ total_ms, processing_ms: data.timing?.processing_ms, duration: data.duration, mock: !!data.mock });
      if (data.mock !== !!model?.mock) getModel().then(setModel); // backend асах/унтрахад sidebar-ыг шинэчилнэ
    } catch (e) {
      setErr(e instanceof Error ? e.message : String(e));
      if (!(e instanceof UserError)) toast.error("Шинжилгээ амжилтгүй боллоо");
    } finally {
      setBusy(false);
    }
  }, [minDur, maxDur, model?.mock]);

  // "Өөр файл оруулах": дээд талын файл сонгох цонхыг нээнэ
  const replace = useCallback(() => {
    window.scrollTo({ top: 0, behavior: "smooth" });
    document.getElementById("ser-file-input")?.click();
  }, []);

  return (
    <div className="flex min-h-screen flex-col bg-[#fafafa] dark:bg-background">
      <Header tab={tab} onTab={setTab} />
      <div className="mx-auto flex w-full max-w-[1216px] flex-1 flex-wrap items-start gap-6 px-4 pb-12 pt-20 sm:px-8">
        <main className="flex min-w-0 flex-[999_1_560px] flex-col gap-5">
          {tab === "analyze" ? (
            <>
              <InputPanel busy={busy} onFile={run} minDuration={minDur} maxDuration={maxDur} current={analysis ? { name: analysis.fileName, result: analysis.result } : null} />
              {err && <div role="alert" className="rounded-xl border border-red-500/40 bg-red-500/10 p-3 text-sm">{err}</div>}
              {busy && !analysis && <ResultSkeleton />}
              {analysis ? <ResultPanel analysis={analysis} busy={busy} onReplace={replace} /> : !busy && <HomeIntro />}
            </>
          ) : (
            <ApiDocs model={model} />
          )}
        </main>
        <ModelSidebar model={model} timing={timing} analysis={tab === "analyze" && analysis ? { result: analysis.result, fileName: analysis.fileName } : null} />
      </div>
    </div>
  );
}

function ResultSkeleton() {
  return (
    <div className="space-y-3 rounded-[14px] border bg-card p-6">
      <div className="h-6 w-48 animate-pulse rounded bg-muted" />
      {[0, 1, 2, 3].map((i) => <div key={i} className="h-3 animate-pulse rounded bg-muted" />)}
    </div>
  );
}
