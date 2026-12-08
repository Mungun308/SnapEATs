"use client";
import { useEffect, useState } from "react";
import { useTheme } from "next-themes";
import { AudioLines, Code2, Moon, Sun } from "lucide-react";
import { Button } from "@/components/ui/button";
import { cn } from "@/utils";

export type Tab = "analyze" | "api";

const TABS: { key: Tab; label: string; icon: typeof AudioLines }[] = [
  { key: "analyze", label: "Шинжлэх", icon: AudioLines },
  { key: "api", label: "API", icon: Code2 },
];

export default function Header({ tab, onTab }: { tab: Tab; onTab: (t: Tab) => void }) {
  const { resolvedTheme, setTheme } = useTheme();
  const [mounted, setMounted] = useState(false);
  useEffect(() => setMounted(true), []);
  const dark = mounted && resolvedTheme === "dark";

  return (
    <header className="fixed inset-x-0 top-0 z-50 border-b bg-background/80 backdrop-blur">
      <div className="mx-auto flex h-14 max-w-7xl items-center gap-4 px-4">
        <div className="flex items-center gap-2">
          <div className="flex gap-0.5" aria-hidden>
            {["#8a94a6", "#e5484d", "#3e7bfa", "#f5a524"].map((c) => (
              <span key={c} className="h-4 w-1.5 rounded-full" style={{ background: c }} />
            ))}
          </div>
          <span className="whitespace-nowrap font-semibold tracking-tight">Mon SER</span>
          <span className="hidden text-sm text-muted-foreground sm:inline">· Ярианаас сэтгэл хөдлөл таних систем</span>
        </div>

        <nav className="ml-auto flex items-center gap-1 rounded-full bg-muted p-1" role="tablist">
          {TABS.map(({ key, label, icon: Icon }) => (
            <button
              key={key}
              role="tab"
              aria-selected={tab === key}
              onClick={() => onTab(key)}
              className={cn(
                "flex items-center gap-1.5 rounded-full px-3 py-1 text-sm transition-colors",
                tab === key ? "bg-background font-medium shadow-sm" : "text-muted-foreground hover:text-foreground"
              )}
            >
              <Icon className="size-4" />
              {label}
            </button>
          ))}
        </nav>

        <Button variant="ghost" size="icon" aria-label="Өнгөний горим солих" onClick={() => setTheme(dark ? "light" : "dark")}>
          {dark ? <Sun className="size-4" /> : <Moon className="size-4" />}
        </Button>
      </div>
    </header>
  );
}
