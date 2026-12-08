"use client";
import { useRef, useState } from "react";
import { Loader2, Music, Upload } from "lucide-react";
import { CHUNK_S, MAX_FILE_MB, type AnalyzeResult } from "@/lib/api";
import { humanDuration } from "@/lib/emotions";
import { cn } from "@/utils";

type Props = {
  busy: boolean;
  onFile: (f: File) => void;
  minDuration: number;
  maxDuration: number;
  current: { name: string; result: AnalyzeResult } | null;
};

const EXT = /\.(wav|mp3|m4a|aac|ogg|oga|opus|webm|flac)$/i;

export default function InputPanel({ busy, onFile, minDuration, maxDuration, current }: Props) {
  const [drag, setDrag] = useState(false);
  const [warn, setWarn] = useState<string | null>(null);
  const input = useRef<HTMLInputElement>(null);

  function pick(f?: File | null) {
    if (!f) return;
    if (!f.type.startsWith("audio/") && !EXT.test(f.name)) return setWarn("Зөвхөн аудио файл оруулна уу (WAV, MP3, M4A, OGG, WEBM, FLAC).");
    if (f.size > MAX_FILE_MB * 1024 * 1024) return setWarn(`Файл хэт том байна. ${MAX_FILE_MB}MB-аас бага файл оруулна уу.`);
    setWarn(null);
    onFile(f);
  }

  const n = current?.result.segments.length ?? 0;

  return (
    <section className="rounded-[14px] border bg-card p-6">
      <h1 className="text-[22px] font-semibold tracking-tight">Ярианаас сэтгэл хөдлөл таних</h1>
      <p className="mt-1.5 text-sm text-muted-foreground">
        Аудио файлаа оруулна уу. {CHUNK_S / 60} минутаас урт аудиог {CHUNK_S / 60} минутаар хэсэглэн шинжилнэ.
      </p>

      <button
        type="button"
        disabled={busy}
        onClick={() => input.current?.click()}
        onDragOver={(e) => { e.preventDefault(); setDrag(true); }}
        onDragLeave={() => setDrag(false)}
        onDrop={(e) => { e.preventDefault(); setDrag(false); if (!busy) pick(e.dataTransfer.files?.[0]); }}
        className={cn(
          "mt-4 flex w-full flex-col items-center gap-2 rounded-xl border-2 border-dashed px-4 py-7 text-center transition-colors",
          drag ? "border-foreground/50 bg-muted" : "border-zinc-300 hover:bg-muted/60 dark:border-zinc-700",
          busy && "cursor-wait opacity-60"
        )}
      >
        {busy ? <Loader2 className="size-[26px] animate-spin text-muted-foreground" /> : <Upload className="size-[26px] text-muted-foreground" />}
        <span className="text-[15px] font-medium">{busy ? "Шинжилж байна…" : "Файл оруулах"}</span>
        <span className="text-[13px] text-muted-foreground">
          WAV · MP3 · M4A · OGG · WEBM · FLAC, ≤ {MAX_FILE_MB}MB, {minDuration} секундээс урт, {humanDuration(maxDuration)} хүртэл
        </span>
      </button>
      <input ref={input} id="ser-file-input" type="file" accept="audio/*" className="hidden" onChange={(e) => { pick(e.target.files?.[0]); e.target.value = ""; }} />

      {current && (
        <div className="mt-3 flex flex-wrap items-center gap-2.5 rounded-[10px] bg-muted px-3 py-2.5 text-sm">
          <Music className="size-4 text-muted-foreground" />
          <b className="font-semibold">{current.name}</b>
          <span className="text-muted-foreground">
            · {humanDuration(current.result.duration)}{n > 1 ? ` · ${n} хэсэгт хувааж шинжлэв` : ""}
          </span>
        </div>
      )}
      {warn && <div className="mt-3 rounded-lg border border-amber-500/40 bg-amber-500/10 p-2.5 text-sm">{warn}</div>}
    </section>
  );
}
