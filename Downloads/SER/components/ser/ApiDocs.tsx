"use client";
import { useState } from "react";
import { Check, Copy } from "lucide-react";
import { API_URL, CHUNK_S, MAX_FILE_MB, MIN_DURATION_S, type ModelInfo } from "@/lib/api";
import { cn } from "@/utils";

function CodeBlock({ code }: { code: string }) {
  const [ok, setOk] = useState(false);
  return (
    <div className="relative">
      <pre className="overflow-x-auto whitespace-pre rounded-[10px] bg-[#0a0a0b] p-4 font-mono text-[13px] leading-relaxed text-zinc-100"><code>{code}</code></pre>
      <button
        type="button"
        onClick={() => { navigator.clipboard.writeText(code); setOk(true); setTimeout(() => setOk(false), 1500); }}
        className="absolute right-2 top-2 flex items-center gap-1 rounded-md bg-white/10 px-2.5 py-1 text-xs text-zinc-100 hover:bg-white/20"
      >
        {ok ? <Check className="size-3.5" /> : <Copy className="size-3.5" />}{ok ? "Хуулсан" : "Хуулах"}
      </button>
    </div>
  );
}

function Method({ m }: { m: "GET" | "POST" }) {
  return (
    <span className={cn("rounded-md px-2 py-0.5 font-mono text-xs font-bold",
      m === "GET" ? "bg-[#e7f6ee] text-[#1a7f4b]" : "bg-[#eaf1ff] text-[#2f63d6]")}>{m}</span>
  );
}

const Card = ({ children, className }: { children: React.ReactNode; className?: string }) => (
  <section className={cn("rounded-[14px] border bg-card p-6", className)}>{children}</section>
);

export default function ApiDocs({ model }: { model: ModelInfo | null }) {
  const base = API_URL;
  const [lang, setLang] = useState<"curl" | "Python" | "JavaScript">("curl");
  const chunkMin = (model?.chunk_s ?? CHUNK_S) / 60;

  const code = {
    curl: `curl -X POST ${base}/v1/analyze \\\n  -F "file=@yaria.mp3"`,
    Python: `import requests

with open("yaria.mp3", "rb") as f:
    r = requests.post("${base}/v1/analyze", files={"file": f})
res = r.json()

print(res["overall"]["label"])      # "angry"
for s in res["segments"]:
    print(s["start"], s["end"], s["label"])`,
    JavaScript: `const fd = new FormData();
fd.append("file", fileInput.files[0]);

const r = await fetch("${base}/v1/analyze", { method: "POST", body: fd });
const res = await r.json();
console.log(res.overall.label, res.segments);`,
  }[lang];

  const sample = `{
  "duration": 432.0,
  "overall": {
    "label": "angry",
    "probs": { "neutral": 0.38, "angry": 0.45, "sad": 0.08, "happy": 0.09 }
  },
  "segments": [
    { "start": 0,   "end": 120, "label": "neutral",
      "probs": { "neutral": 0.62, "angry": 0.21, "sad": 0.09, "happy": 0.08 } },
    { "start": 120, "end": 240, "label": "angry",
      "probs": { "neutral": 0.25, "angry": 0.58, "sad": 0.07, "happy": 0.10 } }
  ],
  "windows": [
    { "start": 0,  "end": 10, "label": "neutral", "confidence": 0.71,
      "probs": { "neutral": 0.71, "angry": 0.14, "sad": 0.08, "happy": 0.07 } },
    { "start": 10, "end": 20, "label": "angry", "confidence": 0.52,
      "probs": { "neutral": 0.30, "angry": 0.52, "sad": 0.10, "happy": 0.08 } }
  ],
  "window_s": 10,
  "timing": { "processing_ms": 1800 },
  "model": { "version": "${model?.version && !model.mock ? model.version : "v0.3"}" }
}`;

  const fields: [string, string, string][] = [
    ["duration", "тоо", "Аудионы нийт урт (секунд)"],
    ["overall.label", "текст", "Бүх ярианд давамгайлсан сэтгэл хөдлөл: neutral, angry, sad, happy"],
    ["overall.probs", "объект", "4 сэтгэл хөдлөлийн магадлал, нийлбэр нь 1. Жишээ нь 0.45 = 45%"],
    ["segments", "жагсаалт", `${chunkMin} минутын хэсэг бүрийн үр дүн. ${chunkMin} минутаас богино аудиод 1 хэсэг`],
    ["segments[].start, end", "тоо", "Хэсгийн эхлэх, дуусах хугацаа (секунд)"],
    ["segments[].label, probs", "текст, объект", "Тухайн хэсгийн давамгай сэтгэл хөдлөл ба магадлал"],
    ["windows", "жагсаалт", "10 секунд тутмын таамаглал (timeline). Хэсэг бүрийг 10 секундын давхцалгүй цонхоор шинжилнэ"],
    ["windows[].confidence", "тоо", "Хамгийн өндөр магадлал. 0.4-өөс бага бол вэб дээр \"Тодорхойгүй\" гэж харуулна"],
    ["timing.processing_ms", "тоо", "Сервер дээр шинжилсэн хугацаа (миллисекунд)"],
  ];

  const errors: [string, string][] = [
    ["400", `Аудиог уншиж чадсангүй, эсвэл ${MIN_DURATION_S} секундээс богино / хэт урт`],
    ["413", `Файл ${MAX_FILE_MB}MB-аас том`],
    ["422", "file талбар илгээгдээгүй"],
    ["503", "Загвар ачаалагдаагүй байна"],
  ];

  return (
    <div className="flex flex-col gap-5">
      <Card>
        <h1 className="text-[22px] font-semibold tracking-tight">API — өөрийн программаас ашиглах</h1>
        <p className="mt-1.5 text-sm leading-relaxed text-muted-foreground">
          Аудио файл илгээхэд 4 сэтгэл хөдлөлийн хувийг JSON хэлбэрээр буцаана. Бүртгэл, түлхүүр шаардлагагүй. Вэб дээрх шинжилгээ ч яг энэ API-г ашигладаг.
        </p>
        <div className="mt-4 grid gap-2.5 sm:grid-cols-3">
          <div className="rounded-[10px] bg-muted p-3"><div className="text-xs text-muted-foreground">Хаяг (Base URL)</div><div className="mt-1 break-all font-mono text-[13px]">{base}</div></div>
          <div className="rounded-[10px] bg-muted p-3"><div className="text-xs text-muted-foreground">Илгээх</div><div className="mt-1 text-sm">Аудио файл, <code className="font-mono">file</code> нэртэй</div></div>
          <div className="rounded-[10px] bg-muted p-3"><div className="text-xs text-muted-foreground">Хүлээж авах</div><div className="mt-1 text-sm">JSON: ерөнхий, {chunkMin} минутын хэсгүүд, 10 секундын цонхнууд</div></div>
        </div>
      </Card>

      <Card className="flex flex-col gap-3.5">
        <div className="flex flex-wrap items-center gap-2.5">
          <Method m="POST" />
          <code className="font-mono text-base font-semibold">/v1/analyze</code>
          <span className="text-sm text-muted-foreground">— аудионы сэтгэл хөдлөл таних</span>
        </div>
        <div className="flex gap-1" role="tablist">
          {(["curl", "Python", "JavaScript"] as const).map((k) => (
            <button key={k} type="button" role="tab" aria-selected={lang === k} onClick={() => setLang(k)}
              className={cn("rounded-md px-3 py-1.5 text-[13px]", lang === k ? "bg-foreground text-background" : "text-zinc-600 hover:bg-muted dark:text-zinc-400")}>
              {k}
            </button>
          ))}
        </div>
        <CodeBlock code={code} />
        <h3 className="mt-1.5 text-[15px] font-semibold">Хариуны жишээ</h3>
        <CodeBlock code={sample} />
        <div className="overflow-x-auto">
          <table className="w-full border-collapse">
            <thead>
              <tr className="text-left text-xs text-muted-foreground">
                <th className="pb-2 pr-3 font-medium">Талбар</th><th className="pb-2 pr-3 font-medium">Төрөл</th><th className="pb-2 font-medium">Утга</th>
              </tr>
            </thead>
            <tbody>
              {fields.map(([f, t, d]) => (
                <tr key={f} className="border-t border-zinc-100 dark:border-zinc-800">
                  <td className="whitespace-nowrap py-2.5 pr-3 font-mono text-[13px]">{f}</td>
                  <td className="whitespace-nowrap py-2.5 pr-3 text-[13px] text-muted-foreground">{t}</td>
                  <td className="py-2.5 text-sm">{d}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Card>

      <Card className="flex flex-col gap-3">
        <div className="flex flex-wrap items-center gap-2.5">
          <Method m="GET" />
          <code className="font-mono text-base font-semibold">/v1/model</code>
          <span className="text-sm text-muted-foreground">— загварын мэдээлэл ба нарийвчлал</span>
        </div>
        <CodeBlock code={`curl ${base}/v1/model`} />
      </Card>

      <Card>
        <h3 className="mb-2 text-[15px] font-semibold">Алдааны хариу</h3>
        <table className="w-full border-collapse">
          <tbody>
            {errors.map(([c, d]) => (
              <tr key={c} className="border-t border-zinc-100 dark:border-zinc-800">
                <td className="w-14 py-2.5 pr-3 font-mono text-[13px]">{c}</td><td className="py-2.5 text-sm">{d}</td>
              </tr>
            ))}
          </tbody>
        </table>
        <div className="mt-3"><CodeBlock code={`{ "detail": "Аудио хэт богино байна (0.8с < ${MIN_DURATION_S}с)" }`} /></div>
      </Card>
    </div>
  );
}
