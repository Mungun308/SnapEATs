// 4 ангийн нэг эх сурвалж: нэр, өнгө, тайлбар.
// Модель өөр ангитай болбол зөвхөн энэ файлыг засна.

export type EmotionKey = "neutral" | "angry" | "sad" | "happy";

export type EmotionMeta = {
  key: EmotionKey;
  mn: string;      // монгол нэр
  color: string;   // bar-ын өнгө
  track: string;   // bar-ын арын өнгө / цайвар дэвсгэр
  fg: string;      // цайвар дэвсгэр дээрх бичгийн өнгө (4.5:1 тодрол)
  hint: string;    // нүүр хуудасны богино тайлбар
  summary: string; // үр дүнгийн нэг өгүүлбэр
};

export const EMOTIONS: EmotionMeta[] = [
  { key: "neutral", mn: "Энгийн тайван", color: "#8a94a6", track: "#eef0f3", fg: "#5b6577",
    hint: "Тайван, ердийн өнгө аяс", summary: "Ярианы өнгө аяс ихэвчлэн тайван, ердийн байна." },
  { key: "angry", mn: "Уур уцаартай", color: "#e5484d", track: "#fdeced", fg: "#c2363b",
    hint: "Чанга, хурц, бухимдсан", summary: "Ярианд уур бухимдлын шинж давамгайлж байна." },
  { key: "sad", mn: "Гунигтай урам хугарсан", color: "#3e7bfa", track: "#eaf1ff", fg: "#2f63d6",
    hint: "Намуухан, урам хугарсан", summary: "Ярианы өнгө аясанд гуниг, урам хугарсан шинж давамгайлж байна." },
  { key: "happy", mn: "Баяр баясгалантай", color: "#f5a524", track: "#fef4e2", fg: "#9a6206",
    hint: "Хөгжилтэй, эрч хүчтэй", summary: "Ярианд баяр хөөр, эрч хүчтэй шинж давамгайлж байна." },
];

const BY_KEY = Object.fromEntries(EMOTIONS.map((e) => [e.key, e])) as Record<string, EmotionMeta>;

// Тодорхойгүй анги ирвэл саарал өнгөөр, нэрийг нь шууд харуулна
export function emo(key: string): EmotionMeta {
  return BY_KEY[key] ?? { key: key as EmotionKey, mn: key, color: "#a1a1aa", track: "#f4f4f5", fg: "#52525b", hint: "", summary: "" };
}

// Магадлалуудыг EMOTIONS-ийн дарааллаар (байхгүйг нь 0) буцаана
export function orderedProbs(probs: Record<string, number>): [string, number][] {
  const known = EMOTIONS.map((e) => [e.key, probs[e.key] ?? 0] as [string, number]);
  const extra = Object.entries(probs).filter(([k]) => !BY_KEY[k]);
  return [...known, ...extra];
}

export const pct = (v: number) => `${Math.round(v * 100)}%`;

export const mmss = (s: number) => `${Math.floor(s / 60)}:${String(Math.floor(s % 60)).padStart(2, "0")}`;

export function humanDuration(s: number) {
  const m = Math.floor(s / 60), r = Math.round(s % 60);
  return m ? `${m} мин${r ? ` ${r} сек` : ""}` : `${r} сек`;
}
