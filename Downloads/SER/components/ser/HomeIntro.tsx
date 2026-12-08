import { Activity, BarChart3, Upload } from "lucide-react";
import { EMOTIONS } from "@/lib/emotions";

const STEPS = [
  { icon: Upload, title: "Аудио оруулна", text: "Дурын аудио файлыг системд оруулна." },
  { icon: Activity, title: "Загвар шинжилнэ", text: "Аудио файл дээр дүн шинжилгээ хийнэ." },
  { icon: BarChart3, title: "Үр дүнг гаргана", text: "Сэтгэл хөдлөл бүрийн хувь, хэсэг тус бүрийн үр дүн." },
];

// Аудио оруулахаас өмнө харагдах хэсэг
export default function HomeIntro() {
  return (
    <>
      <section className="rounded-[14px] border bg-card p-6">
        <h2 className="text-lg font-semibold">Хэрхэн ажилладаг вэ?</h2>
        <div className="mt-4 grid gap-3 sm:grid-cols-3">
          {STEPS.map(({ icon: Icon, title, text }, i) => (
            <div key={title} className="flex flex-col gap-2 rounded-xl border border-zinc-100 bg-zinc-50 p-4 dark:border-zinc-800 dark:bg-zinc-900">
              <div className="flex items-center gap-2.5">
                <span className="flex size-8 items-center justify-center rounded-full bg-foreground text-sm font-semibold text-background">{i + 1}</span>
                <Icon className="size-5 text-muted-foreground" />
              </div>
              <div className="text-[15px] font-semibold">{title}</div>
              <div className="text-[13px] leading-relaxed text-zinc-600 dark:text-zinc-400">{text}</div>
            </div>
          ))}
        </div>
      </section>

      <section className="rounded-[14px] border bg-card p-6">
        <h2 className="text-lg font-semibold">Танилтад багтсан сэтгэл хөдлөлийн ангиллууд</h2>
        <div className="mt-4 grid gap-2.5 sm:grid-cols-2">
          {EMOTIONS.map((e) => (
            <div key={e.key} className="flex items-start gap-3 rounded-xl p-3.5" style={{ background: e.track }}>
              <span className="h-9 w-2.5 shrink-0 rounded" style={{ background: e.color }} />
              <div>
                <div className="text-[15px] font-semibold text-zinc-900">{e.mn}</div>
                <div className="mt-0.5 text-[13px] text-zinc-600">{e.hint}</div>
              </div>
            </div>
          ))}
        </div>
      </section>
    </>
  );
}
