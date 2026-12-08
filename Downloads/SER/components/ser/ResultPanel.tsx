"use client";
import { FlaskConical } from "lucide-react";
import { cn } from "@/utils";
import TimelineView from "./TimelineView";
import type { Analysis } from "./SerApp";

export default function ResultPanel({ analysis, busy, onReplace }: { analysis: Analysis; busy: boolean; onReplace: () => void }) {
  const { result } = analysis;

  return (
    <div className={cn("flex flex-col gap-6 transition-opacity", busy && "opacity-50")}>
      {result.mock && (
        <div className="flex items-start gap-2 rounded-xl border border-violet-500/40 bg-violet-500/10 p-3 text-sm">
          <FlaskConical className="mt-0.5 size-4 shrink-0" />
          <span><b>Жишээ горим.</b> Загвар хараахан залгагдаагүй тул доорх тоо нь интерфэйсийг харуулах жишээ утга, бодит таамаглал биш.</span>
        </div>
      )}
      <TimelineView key={analysis.audioUrl} result={result} audioUrl={analysis.audioUrl} fileName={analysis.fileName} onReplace={onReplace} />
    </div>
  );
}
