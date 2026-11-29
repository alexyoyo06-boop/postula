"use client";

import { motion } from "motion/react";
import { useState } from "react";
import { ApiError } from "@/lib/api";
import { KNOWN_SOURCES, MODALITY_LABEL, sourceColor } from "@/lib/format";
import type { ApplicationInput, Modality } from "@/lib/types";
import { ErrorNote, Segmented } from "./ui";

interface Props {
  initial?: Partial<ApplicationInput>;
  submitLabel: string;
  /** En la creación se elige si ya está enviada o solo guardada. */
  askInitialStatus?: boolean;
  onSubmit: (input: ApplicationInput) => Promise<void>;
}

const num = (v: FormDataEntryValue | null) => {
  const s = String(v ?? "").replace(/[^\d]/g, "");
  return s ? Number(s) : null;
};
const str = (v: FormDataEntryValue | null) => {
  const s = String(v ?? "").trim();
  return s || null;
};

export function ApplicationForm({ initial = {}, submitLabel, askInitialStatus, onSubmit }: Props) {
  const [modality, setModality] = useState<Modality | "">(initial.modality ?? "");
  const [sent, setSent] = useState<"yes" | "no">(initial.status === "SAVED" ? "no" : "yes");
  const [source, setSource] = useState(initial.source ?? "");
  const [more, setMore] = useState(Boolean(initial.salaryMin || initial.notes || initial.appliedAt));
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);

  async function handle(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const f = new FormData(e.currentTarget);
    setBusy(true);
    setError(null);
    setFieldErrors({});
    try {
      await onSubmit({
        company: String(f.get("company")).trim(),
        position: String(f.get("position")).trim(),
        url: str(f.get("url")),
        source: source.trim() || null,
        location: str(f.get("location")),
        modality: modality || null,
        salaryMin: num(f.get("salaryMin")),
        salaryMax: num(f.get("salaryMax")),
        appliedAt: str(f.get("appliedAt")),
        followUpAt: str(f.get("followUpAt")),
        notes: str(f.get("notes")),
        ...(askInitialStatus ? { status: sent === "yes" ? "APPLIED" : "SAVED" } : {}),
      });
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
        setFieldErrors(err.fieldErrors);
      } else {
        setError("Algo ha fallado. Inténtalo otra vez.");
      }
      setBusy(false);
    }
  }

  const fe = (k: string) =>
    fieldErrors[k] && <span className="text-sm font-semibold text-[var(--st-rejected)]">{fieldErrors[k]}</span>;

  return (
    <form onSubmit={handle} className="grid gap-5">
      <div className="grid gap-5 md:grid-cols-2">
        <Field label="Empresa">
          <input name="company" required maxLength={150} defaultValue={initial.company ?? ""} className="field" placeholder="Ej. Glovo" />
          {fe("company")}
        </Field>
        <Field label="Puesto">
          <input name="position" required maxLength={150} defaultValue={initial.position ?? ""} className="field" placeholder="Ej. Frontend Junior" />
          {fe("position")}
        </Field>
      </div>

      <Field label="¿Dónde la viste?">
        <div className="flex flex-wrap gap-2">
          {KNOWN_SOURCES.map((s) => (
            <motion.button
              key={s}
              type="button"
              whileTap={{ scale: 0.94 }}
              onClick={() => setSource(source === s ? "" : s)}
              className={`inline-flex min-h-11 items-center gap-2 rounded-full px-4 text-[0.92rem] font-bold transition-colors ${
                source === s ? "bg-text text-bg" : "border-[1.5px] border-line bg-surface"
              }`}
            >
              <span className="size-2.5 rounded-full" style={{ background: sourceColor(s) }} />
              {s}
            </motion.button>
          ))}
        </div>
      </Field>

      {askInitialStatus && (
        <Field label="¿Ya la has enviado?">
          <Segmented
            id="sent"
            value={sent}
            onChange={setSent}
            options={[
              { value: "yes", label: "Sí, enviada" },
              { value: "no", label: "La guardo para luego" },
            ]}
          />
        </Field>
      )}

      <div className="grid gap-5 md:grid-cols-2">
        <Field label="Ciudad">
          <input name="location" maxLength={150} defaultValue={initial.location ?? ""} className="field" placeholder="Ej. Barcelona" />
        </Field>
        <Field label="Modalidad">
          <Segmented
            id="modality"
            value={modality}
            onChange={setModality}
            options={[
              { value: "", label: "—" },
              ...(Object.keys(MODALITY_LABEL) as Modality[]).map((m) => ({ value: m, label: MODALITY_LABEL[m] })),
            ]}
          />
        </Field>
      </div>

      <Field label="Enlace a la oferta">
        <input name="url" type="url" maxLength={500} defaultValue={initial.url ?? ""} placeholder="https://" className="field" />
      </Field>

      <button
        type="button"
        onClick={() => setMore((m) => !m)}
        className="justify-self-start text-[0.95rem] font-bold text-primary"
      >
        {more ? "− Menos detalles" : "+ Sueldo, fechas y notas"}
      </button>

      {more && (
        <motion.div initial={{ opacity: 0, y: -8 }} animate={{ opacity: 1, y: 0 }} className="grid gap-5">
          <div className="grid grid-cols-2 gap-4">
            <Field label="Sueldo desde (€/año)">
              <input name="salaryMin" inputMode="numeric" defaultValue={initial.salaryMin ?? ""} className="field tabular" placeholder="24000" />
            </Field>
            <Field label="Hasta">
              <input name="salaryMax" inputMode="numeric" defaultValue={initial.salaryMax ?? ""} className="field tabular" placeholder="30000" />
            </Field>
          </div>
          {fe("salaryRangeValid")}
          <div className="grid grid-cols-2 gap-4">
            <Field label="Enviada el">
              <input name="appliedAt" type="date" defaultValue={initial.appliedAt ?? ""} className="field" />
            </Field>
            <Field label="Avisarme el">
              <input name="followUpAt" type="date" defaultValue={initial.followUpAt ?? ""} className="field" />
            </Field>
          </div>
          <p className="-mt-2 text-sm text-muted">Si lo dejas vacío, te avisamos a los 7 días de enviarla.</p>
          <Field label="Notas">
            <textarea
              name="notes"
              rows={4}
              maxLength={10000}
              defaultValue={initial.notes ?? ""}
              placeholder="Contacto de RRHH, requisitos, cómo fue la llamada…"
              className="field resize-y"
            />
          </Field>
        </motion.div>
      )}

      {error && <ErrorNote>{error}</ErrorNote>}
      <motion.button whileTap={{ scale: 0.97 }} className="btn btn-primary mt-2 text-lg" style={{ minHeight: "3.75rem" }} disabled={busy}>
        {busy ? "Guardando…" : submitLabel}
      </motion.button>
    </form>
  );
}

function Field({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <div className="grid content-start gap-2">
      <span className="label">{label}</span>
      {children}
    </div>
  );
}
