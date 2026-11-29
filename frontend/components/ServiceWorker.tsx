"use client";

import { useEffect } from "react";

/** Registra el service worker (app instalable + pantalla "sin conexión"). Solo en producción. */
export function ServiceWorker() {
  useEffect(() => {
    if (process.env.NODE_ENV !== "production" || !("serviceWorker" in navigator)) return;
    navigator.serviceWorker.register("/sw.js").catch(() => {
      /* sin SW la app funciona igual */
    });
  }, []);
  return null;
}
