"use client";
import { motion } from "motion/react";
import { emo, orderedProbs, pct } from "@/lib/emotions";
import type { Probs } from "@/lib/api";
import { cn } from "@/utils";

// Сэтгэл хөдлөл бүр өөрийн өнгөтэй bar. Дараалал тогтмол, хамгийн өндрийг тодруулна.
export default function EmotionBars({ probs, size = "md" }: { probs: Probs; size?: "sm" | "md" }) {
  const rows = orderedProbs(probs);
  const top = Math.max(...rows.map((r) => r[1]));
  const md = size === "md";
  return (
    <div className={md ? "space-y-3" : "space-y-[7px]"}>
      {rows.map(([k, v]) => {
        const e = emo(k);
        const isTop = v === top;
        return (
          <div key={k} className={cn("flex items-center", md ? "gap-3" : "gap-2")}>
            <div className={cn("shrink-0", md ? "w-44 text-[15px]" : "w-40 text-[13px]", isTop && "font-semibold")}>{e.mn}</div>
            <div className={cn("relative flex-1 overflow-hidden rounded-full", md ? "h-3.5" : "h-2")} style={{ background: e.track }}>
              <motion.div
                className="absolute inset-y-0 left-0 rounded-full"
                style={{ background: e.color }}
                initial={{ width: 0 }}
                animate={{ width: `${Math.max(0, Math.min(1, v)) * 100}%` }}
                transition={{ type: "spring", stiffness: 120, damping: 20 }}
              />
            </div>
            <div className={cn("shrink-0 text-right tabular-nums", md ? "w-12 text-[15px]" : "w-9 text-[13px] text-muted-foreground", md && isTop && "font-semibold")}>
              {pct(v)}
            </div>
          </div>
        );
      })}
    </div>
  );
}
