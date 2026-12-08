// Шинжилгээний үр дүнг файл болгон татах (JSON бүтнээр, CSV 10 секундын цонх тус бүрээр)
import type { AnalyzeResult, TimeWindow } from "./api";
import { EMOTIONS } from "./emotions";

function save(content: string, name: string, type: string) {
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([content], { type }));
  a.download = name;
  a.click();
  URL.revokeObjectURL(a.href);
}

const base = (fileName: string) => fileName.replace(/\.[^.]+$/, "");

export function downloadJson(result: AnalyzeResult, fileName: string) {
  save(JSON.stringify({ file: fileName, ...result }, null, 2), `${base(fileName)}-ser.json`, "application/json");
}

export function downloadCsv(windows: TimeWindow[], fileName: string) {
  const head = ["start_s", "end_s", "label", "confidence", ...EMOTIONS.map((e) => e.key)];
  const rows = windows.map((w) => [w.start, w.end, w.label, w.confidence.toFixed(4), ...EMOTIONS.map((e) => (w.probs[e.key] ?? 0).toFixed(4))]);
  // Excel-д кирилл зөв харагдахын тулд UTF-8 BOM нэмнэ
  save("﻿" + [head, ...rows].map((r) => r.join(",")).join("\n"), `${base(fileName)}-ser.csv`, "text/csv;charset=utf-8");
}
