import type { Modality, Status } from "./types";

export const STATUS_LABEL: Record<Status, string> = {
  SAVED: "Guardada",
  APPLIED: "Enviada",
  INTERVIEW: "Entrevista",
  TECHNICAL_TEST: "Prueba técnica",
  OFFER: "Oferta",
  ACCEPTED: "Aceptada",
  REJECTED: "Rechazada",
  WITHDRAWN: "Descartada",
};

/** Verbo para el botón que mueve a ese estado. */
export const STATUS_ACTION: Record<Status, string> = {
  SAVED: "Guardar",
  APPLIED: "La he enviado",
  INTERVIEW: "Me llaman a entrevista",
  TECHNICAL_TEST: "Tengo prueba técnica",
  OFFER: "¡Me hacen oferta!",
  ACCEPTED: "Acepto la oferta",
  REJECTED: "Me han rechazado",
  WITHDRAWN: "La descarto",
};

/** Orden en el tablero: lo más avanzado arriba. */
export const ACTIVE_ORDER: Status[] = ["OFFER", "TECHNICAL_TEST", "INTERVIEW", "APPLIED", "SAVED"];
export const CLOSED: Status[] = ["ACCEPTED", "REJECTED", "WITHDRAWN"];

export const MODALITY_LABEL: Record<Modality, string> = {
  ONSITE: "Presencial",
  HYBRID: "Híbrido",
  REMOTE: "Remoto",
};

/** Color de cada portal (sin logos: solo un punto y el nombre). */
const SOURCE_COLOR: Record<string, string> = {
  linkedin: "#0a66c2",
  infojobs: "#167db7",
  indeed: "#2557a7",
  tecnoempleo: "#e5671b",
  glassdoor: "#0caa41",
  adzuna: "#5a2ca0",
  manfred: "#111111",
  "web de la empresa": "#57524a",
};

export function sourceColor(source: string | null | undefined): string {
  if (!source) return "var(--muted)";
  return SOURCE_COLOR[source.toLowerCase()] ?? "var(--primary)";
}

export const KNOWN_SOURCES = ["LinkedIn", "InfoJobs", "Indeed", "Tecnoempleo", "Glassdoor", "Web de la empresa"];

const dateFmt = new Intl.DateTimeFormat("es-ES", { day: "numeric", month: "short" });
const longDateFmt = new Intl.DateTimeFormat("es-ES", {
  weekday: "long",
  day: "numeric",
  month: "long",
  year: "numeric",
});

/** "2026-11-21" → "21 nov" (sin desfases de zona horaria). */
export function shortDate(iso: string | null | undefined): string {
  if (!iso) return "—";
  const [y, m, d] = iso.slice(0, 10).split("-").map(Number);
  return dateFmt.format(new Date(y, m - 1, d)).replace(".", "");
}

export function longToday(): string {
  const s = longDateFmt.format(new Date());
  return s.charAt(0).toUpperCase() + s.slice(1);
}

export function daysAgo(iso: string | null | undefined): string {
  if (!iso) return "";
  const [y, m, d] = iso.slice(0, 10).split("-").map(Number);
  const then = new Date(y, m - 1, d).getTime();
  const now = new Date();
  const today = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime();
  const days = Math.round((today - then) / 86_400_000);
  if (days === 0) return "hoy";
  if (days === 1) return "ayer";
  if (days < 0) return `en ${-days} d`;
  if (days < 30) return `hace ${days} d`;
  return `hace ${Math.round(days / 30)} m`;
}

const money = new Intl.NumberFormat("es-ES", { maximumFractionDigits: 0 });

export function salary(min: number | null, max: number | null): string | null {
  const k = (n: number) => `${money.format(Math.round(n / 1000))}k`;
  if (min && max && min !== max) return `${k(min)}–${k(max)} €`;
  if (min || max) return `${k((min ?? max)!)} €`;
  return null;
}

export function percent(r: number): string {
  return `${Math.round(r * 100)}%`;
}

export function todayIso(): string {
  const d = new Date();
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}
