"use client";

import { motion } from "motion/react";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { Logo } from "@/components/Nav";
import { CompanyAvatar, ErrorNote, Segmented, StatusPill } from "@/components/ui";
import type { Status } from "@/lib/types";

type Mode = "login" | "register";

/** Tarjetas de ejemplo que flotan en la portada. */
const PREVIEW: { company: string; position: string; status: Status; rotate: number }[] = [
  { company: "Factorial", position: "Junior Full Stack", status: "OFFER", rotate: -4 },
  { company: "Holaluz", position: "Frontend React", status: "INTERVIEW", rotate: 3 },
  { company: "EDISA", position: "Programador Java", status: "APPLIED", rotate: -2 },
];

export default function LoginPage() {
  const router = useRouter();
  const [mode, setMode] = useState<Mode>("login");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState<string | null>(null);

  async function send(payload: Record<string, unknown>, which: string) {
    setBusy(which);
    setError(null);
    const res = await fetch("/api/session", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    }).catch(() => null);
    if (res?.ok) {
      // solo rutas internas: evita redirecciones abiertas a otras webs
      const next = new URLSearchParams(window.location.search).get("next");
      router.replace(next && next.startsWith("/") && !next.startsWith("//") ? next : "/");
      router.refresh();
      return;
    }
    const body = res ? await res.json().catch(() => ({})) : {};
    const fieldErrors = body.errors ? Object.values(body.errors).join(" · ") : "";
    setError(fieldErrors || body.detail || "No se ha podido entrar");
    setBusy(null);
  }

  function onSubmit(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const f = new FormData(e.currentTarget);
    send({ mode, email: f.get("email"), password: f.get("password"), name: f.get("name") }, "form");
  }

  return (
    <main className="grid min-h-dvh md:grid-cols-[1.1fr_1fr]">
      {/* ---------- portada en negro ---------- */}
      <section className="band flex flex-col justify-center px-5 py-10 md:px-14">
        <Logo className="text-3xl" />
        <motion.h1
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ type: "spring", stiffness: 200, damping: 22 }}
          className="cond mt-10 text-[3.6rem] md:text-[4.6rem] xl:text-[5.4rem]"
        >
          Encuentra trabajo <span style={{ color: "var(--ink-accent)" }}>sin perder</span> ninguna oferta.
        </motion.h1>
        <motion.p
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          transition={{ delay: 0.2 }}
          className="mt-6 max-w-md text-lg text-white/65"
        >
          Apunta tus candidaturas en segundos, recibe avisos para hacer seguimiento y descubre qué portal te funciona.
        </motion.p>

        <div className="relative mt-10 hidden h-52 md:block" aria-hidden>
          {PREVIEW.map((p, i) => (
            <motion.div
              key={p.company}
              initial={{ opacity: 0, y: 40, rotate: 0 }}
              animate={{ opacity: 1, y: [0, -8, 0], rotate: p.rotate }}
              transition={{
                opacity: { delay: 0.3 + i * 0.12 },
                rotate: { delay: 0.3 + i * 0.12, type: "spring" },
                y: { delay: 1 + i * 0.4, duration: 4, repeat: Infinity, ease: "easeInOut" },
              }}
              className="absolute flex w-76 items-center gap-3 rounded-2xl bg-white p-4 text-black shadow-[0_20px_40px_-12px_rgba(0,0,0,0.6)]"
              style={{ left: `${i * 16}%`, top: `${i * 22}%`, zIndex: 3 - i }}
            >
              <CompanyAvatar name={p.company} size={44} status={p.status} />
              <div className="min-w-0 flex-1">
                <p className="text-sm font-semibold text-neutral-500">{p.company}</p>
                <p className="truncate font-bold">{p.position}</p>
              </div>
              <StatusPill status={p.status} />
            </motion.div>
          ))}
        </div>
      </section>

      {/* ---------- formulario ---------- */}
      <motion.section
        initial={{ opacity: 0, y: 24, scale: 0.98 }}
        animate={{ opacity: 1, y: 0, scale: 1 }}
        transition={{ delay: 0.1, type: "spring", stiffness: 220, damping: 24 }}
        className="mx-auto flex w-full max-w-md flex-col justify-center px-5 py-10 md:px-0"
      >
        <h2 className="cond mb-6 text-5xl">Entra</h2>
        <motion.button
          type="button"
          whileTap={{ scale: 0.97 }}
          whileHover={{ y: -2 }}
          onClick={() => send({ mode: "demo" }, "demo")}
          disabled={busy !== null}
          className="btn btn-primary w-full text-lg"
          style={{ minHeight: "3.75rem" }}
        >
          {busy === "demo" ? "Abriendo…" : "Ver la demo sin registrarme"}
        </motion.button>
        <p className="mt-2 text-center text-sm text-muted">Entra con datos de ejemplo en un clic.</p>

        <div className="my-7 flex items-center gap-3 text-sm font-semibold text-muted">
          <span className="h-px flex-1 bg-line" /> o usa tu cuenta <span className="h-px flex-1 bg-line" />
        </div>

        <Segmented
          id="login"
          value={mode}
          onChange={setMode}
          options={[
            { value: "login", label: "Entrar" },
            { value: "register", label: "Crear cuenta" },
          ]}
        />

        <form onSubmit={onSubmit} className="mt-5 grid gap-4">
          {mode === "register" && (
            <motion.label initial={{ opacity: 0, height: 0 }} animate={{ opacity: 1, height: "auto" }} className="grid gap-1.5">
              <span className="label">Tu nombre</span>
              <input name="name" required maxLength={100} autoComplete="given-name" className="field" />
            </motion.label>
          )}
          <label className="grid gap-1.5">
            <span className="label">Email</span>
            <input name="email" type="email" required autoComplete="email" className="field" />
          </label>
          <label className="grid gap-1.5">
            <span className="label">Contraseña</span>
            <input
              name="password"
              type="password"
              required
              minLength={mode === "register" ? 8 : undefined}
              autoComplete={mode === "register" ? "new-password" : "current-password"}
              className="field"
              placeholder={mode === "register" ? "Mínimo 8 caracteres" : ""}
            />
          </label>
          {error && <ErrorNote>{error}</ErrorNote>}
          <motion.button whileTap={{ scale: 0.97 }} className="btn btn-dark mt-1" disabled={busy !== null}>
            {busy === "form" ? "Un momento…" : mode === "login" ? "Entrar" : "Crear mi cuenta"}
          </motion.button>
        </form>
      </motion.section>
    </main>
  );
}
