// Аудионы долгионы дүрсийг (bar бүрийн оргил утга) хөтөч дээр тооцоолно.
// 8 кГц рүү бууруулж задалдаг тул 30 минутын аудио ч санах ойд багтана.
import { useEffect, useState } from "react";

const DECODE_SR = 8000;

export async function computePeaks(url: string, barSeconds: number): Promise<number[]> {
  const buf = await (await fetch(url)).arrayBuffer();
  const ctx = new OfflineAudioContext(1, 1, DECODE_SR);
  const audio = await ctx.decodeAudioData(buf);
  const x = audio.getChannelData(0);
  const step = Math.max(1, Math.round(barSeconds * audio.sampleRate));
  const peaks: number[] = [];
  for (let i = 0; i < x.length; i += step) {
    let m = 0;
    const end = Math.min(x.length, i + step);
    for (let j = i; j < end; j++) {
      const v = Math.abs(x[j]);
      if (v > m) m = v;
    }
    peaks.push(m);
  }
  const max = Math.max(...peaks, 1e-6);
  return peaks.map((p) => Math.sqrt(p / max)); // sqrt: нам гүм хэсэг ч харагдана
}

// Задалж чадахгүй бол (хөтөч уг форматыг дэмжихгүй) null буцааж, timeline тогтмол өндөртэй bar ашиглана
export function useWaveform(url: string, barSeconds: number) {
  const [peaks, setPeaks] = useState<number[] | null>(null);
  useEffect(() => {
    let alive = true;
    setPeaks(null);
    computePeaks(url, barSeconds).then((p) => alive && setPeaks(p)).catch(() => alive && setPeaks(null));
    return () => { alive = false; };
  }, [url, barSeconds]);
  return peaks;
}
