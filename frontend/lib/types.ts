export type Status =
  | "SAVED"
  | "APPLIED"
  | "INTERVIEW"
  | "TECHNICAL_TEST"
  | "OFFER"
  | "ACCEPTED"
  | "REJECTED"
  | "WITHDRAWN";

export type Modality = "ONSITE" | "HYBRID" | "REMOTE";

export interface User {
  id: string;
  email: string;
  name: string;
}

export interface ApplicationSummary {
  id: string;
  company: string;
  position: string;
  location: string | null;
  source: string | null;
  modality: Modality | null;
  status: Status;
  salaryMin: number | null;
  salaryMax: number | null;
  appliedAt: string | null;
  followUpAt: string | null;
  needsFollowUp: boolean;
  updatedAt: string;
}

export interface HistoryEntry {
  from: Status | null;
  to: Status;
  note: string | null;
  at: string;
}

export interface ApplicationDetail extends ApplicationSummary {
  url: string | null;
  notes: string | null;
  allowedNext: Status[];
  createdAt: string;
  history: HistoryEntry[];
}

export interface ApplicationInput {
  company: string;
  position: string;
  url?: string | null;
  location?: string | null;
  source?: string | null;
  modality?: Modality | null;
  status?: Status | null;
  salaryMin?: number | null;
  salaryMax?: number | null;
  appliedAt?: string | null;
  followUpAt?: string | null;
  notes?: string | null;
}

export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export interface JobDraft {
  source: string | null;
  externalId: string | null;
  company: string | null;
  position: string | null;
  url: string | null;
  location: string | null;
  modality: Modality | null;
  salaryMin: number | null;
  salaryMax: number | null;
  publishedAt: string | null;
  description: string | null;
}

export interface SearchResult {
  jobs: JobDraft[];
  providers: { name: string; ok: boolean; error: string | null }[];
}

export interface Stats {
  total: number;
  byStatus: Record<Status, number>;
  applied: number;
  responseRate: number;
  interviewRate: number;
  offerRate: number;
  avgDaysToFirstResponse: number | null;
  pendingFollowUps: number;
  weekly: { weekStart: string; count: number }[];
  bySource: { source: string; applied: number; responded: number; responseRate: number }[];
}
