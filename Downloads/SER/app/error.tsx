"use client";

import { Button } from "@/components/ui/button";

export default function Error({ error, reset }: { error: Error; reset: () => void }) {
  return (
    <div className="absolute inset-0 grid place-content-center p-4">
      <div className="max-w-sm rounded-xl border p-4">
        <h1 className="text-base font-medium">Алдаа гарлаа</h1>
        <p className="text-sm text-muted-foreground">{error.message}</p>
        <Button className="mt-4 w-full rounded-full" onClick={reset}>Дахин оролдох</Button>
      </div>
    </div>
  );
}
