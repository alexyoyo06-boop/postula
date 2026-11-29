"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import useSWR from "swr";
import { IconSearch } from "@/components/icons";
import { motion } from "motion/react";
import { CompanyAvatar, Empty, ErrorNote, PageTitle, SourceTag } from "@/components/ui";
import { ApiError, api, fetcher } from "@/lib/api";
import { stashDraft } from "@/lib/draft";
import { MODALITY_LABEL, daysAgo, salary } from "@/lib/format";
import type { JobDraft, SearchResult } from "@/lib/types";

interface ProviderStatus {
  name: string;
  configured: boolean;
}

export default function SearchPage() {
  const router = useRouter();
  const { data: providers } = useSWR<ProviderStatus[]>("jobs/providers", fetcher);
  const [result, setResult] = useState<SearchResult | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [portal, setPortal] = useState<string | null>(null);

  const configured = providers?.filter((p) => p.configured) ?? [];
  const noneConfigured = providers !== undefined && configured.length === 0;

  async function search(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const f = new FormData(e.currentTarget);
    const params = new URLSearchParams({ q: String(f.get("q")) });
    const where = String(f.get("where") ?? "").trim();
    if (where) params.set("where", where);
    setBusy(true);
    setError(null);
    setPortal(null);
    try {
      setResult(await api<SearchResult>(`jobs/search?${params}`));
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Error al buscar");
    } finally {
      setBusy(false);
    }
  }

  function keep(job: JobDraft) {
    stashDraft(job);
    router.push("/nueva");
  }

  const jobs = result?.jobs.filter((j) => portal === null || j.source === portal) ?? [];
  const counts = new Map<string, number>();
  result?.jobs.forEach((j) => counts.set(j.source ?? "?", (counts.get(j.source ?? "?") ?? 0) + 1));

  return (
    <div className="mx-auto max-w-4xl">
      <PageTitle subtitle="Busca a la vez en InfoJobs y Adzuna y guarda las que te gusten.">Buscar ofertas</PageTitle>

      <div className="mt-4 flex flex-wrap gap-2 text-sm">
        {providers?.map((p) => (
          <span
            key={p.name}
            className={`pill ${p.configured ? "bg-surface" : "opacity-60"}`}
          >
            <SourceTag name={p.name} />
            <span className="text-xs">{p.configured ? "✓ conectado" : "sin conectar"}</span>
          </span>
        ))}
      </div>

      {noneConfigured ? (
        <Empty emoji="🔌" title="Conecta un portal para buscar">
          <p>
            El buscador usa las APIs oficiales de <strong>InfoJobs</strong> y <strong>Adzuna</strong>. Las dos son
            gratuitas: se pide una clave y se pone en el servidor (<code>INFOJOBS_CLIENT_ID</code>,{" "}
            <code>ADZUNA_APP_ID</code>…). Mientras tanto, puedes pegar el enlace de cualquier oferta en «Nueva».
          </p>
        </Empty>
      ) : (
        <form onSubmit={search} className="mt-6 grid gap-2 sm:grid-cols-[2fr_1fr_auto]">
          <label className="relative">
            <IconSearch className="absolute top-1/2 left-4 -translate-y-1/2 text-muted" width={20} height={20} />
            <input name="q" required maxLength={100} placeholder="React, Java junior, helpdesk…" className="field rounded-full pl-12" />
          </label>
          <input name="where" maxLength={100} placeholder="📍 Barcelona" className="field rounded-full" />
          <button className="btn btn-primary" disabled={busy}>
            {busy ? "Buscando…" : "Buscar"}
          </button>
        </form>
      )}

      {error && <ErrorNote>{error}</ErrorNote>}
      {result?.providers
        .filter((p) => !p.ok)
        .map((p) => (
          <ErrorNote key={p.name}>{p.error}</ErrorNote>
        ))}

      {result && (
        <>
          <div className="no-scrollbar -mx-4 mt-6 flex gap-2 overflow-x-auto px-4 md:mx-0 md:px-0">
            <Chip active={portal === null} onClick={() => setPortal(null)}>
              Todas <span className="text-xs opacity-70">{result.jobs.length}</span>
            </Chip>
            {[...counts.entries()].map(([name, n]) => (
              <Chip key={name} active={portal === name} onClick={() => setPortal(name)}>
                <SourceTag name={name} /> <span className="text-xs opacity-70">{n}</span>
              </Chip>
            ))}
          </div>

          {jobs.length === 0 ? (
            <Empty emoji="🔍" title="Sin resultados">
              <p>Prueba con otras palabras o sin ciudad.</p>
            </Empty>
          ) : (
            <ul className="mt-4 grid gap-3 md:grid-cols-2">
              {jobs.map((j, i) => (
                <motion.li
                  key={`${j.source}-${j.externalId ?? i}`}
                  initial={{ opacity: 0, y: 16 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ delay: Math.min(i, 10) * 0.04 }}
                  className="card flex flex-col p-5"
                >
                  <div className="flex items-center justify-between text-xs text-muted">
                    <SourceTag name={j.source} />
                    {j.publishedAt && <span>Publicada {daysAgo(j.publishedAt)}</span>}
                  </div>
                  <div className="mt-3 flex items-center gap-3">
                    <CompanyAvatar name={j.company ?? "?"} size={44} />
                    <div className="min-w-0">
                      <p className="truncate font-semibold text-text-2">{j.company ?? "Empresa sin indicar"}</p>
                      <h3 className="font-display text-xl leading-tight font-bold">{j.position}</h3>
                    </div>
                  </div>
                  <p className="mt-2 text-sm font-semibold text-text-2">
                    {[j.location, j.modality && MODALITY_LABEL[j.modality], salary(j.salaryMin, j.salaryMax)]
                      .filter(Boolean)
                      .join(" · ")}
                  </p>
                  {j.description && <p className="mt-2 line-clamp-3 text-sm text-muted">{j.description}</p>}
                  <div className="mt-auto flex gap-2 pt-4">
                    <button onClick={() => keep(j)} className="btn btn-primary btn-sm flex-1">
                      Guardar en Postula
                    </button>
                    {j.url && (
                      <a href={j.url} target="_blank" rel="noopener noreferrer" className="btn btn-soft btn-sm">
                        Ver
                      </a>
                    )}
                  </div>
                </motion.li>
              ))}
            </ul>
          )}
        </>
      )}
    </div>
  );
}

function Chip({ active, onClick, children }: { active: boolean; onClick: () => void; children: React.ReactNode }) {
  return (
    <button
      onClick={onClick}
      className={`inline-flex min-h-11 shrink-0 items-center gap-1.5 rounded-full px-4 text-[0.92rem] font-bold ${
        active ? "bg-text text-bg" : "border-[1.5px] border-line bg-surface"
      }`}
    >
      {children}
    </button>
  );
}
