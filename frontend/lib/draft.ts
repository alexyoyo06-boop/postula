import { useSyncExternalStore } from "react";
import type { ApplicationInput, JobDraft } from "./types";

const KEY = "postula:draft";

/** Pasa una oferta del buscador al formulario de "Nueva" sin meterla en la URL. */
export function stashDraft(d: JobDraft) {
  try {
    sessionStorage.setItem(KEY, JSON.stringify(d));
  } catch {
    /* modo privado: se abre el formulario vacío */
  }
}

export function clearDraft() {
  try {
    sessionStorage.removeItem(KEY);
  } catch {
    /* nada */
  }
}

const read = () => {
  try {
    return sessionStorage.getItem(KEY);
  } catch {
    return null;
  }
};

/**
 * Lee el borrador guardado. En el servidor no hay sessionStorage, así que devuelve null y
 * React lo rellena al hidratar sin desajustes (useSyncExternalStore).
 */
export function useStashedDraft(): JobDraft | null {
  const raw = useSyncExternalStore(
    () => () => {},
    read,
    () => null,
  );
  if (!raw) return null;
  try {
    return JSON.parse(raw) as JobDraft;
  } catch {
    return null;
  }
}

export function draftToInput(d: JobDraft): Partial<ApplicationInput> {
  return {
    company: d.company ?? "",
    position: d.position ?? "",
    url: d.url,
    source: d.source,
    location: d.location,
    modality: d.modality,
    salaryMin: d.salaryMin,
    salaryMax: d.salaryMax,
    notes: d.description,
  };
}
