import "server-only";

export const API_URL = process.env.API_URL ?? "http://localhost:8081";
export const TOKEN_COOKIE = "postula_token";

export const cookieOptions = (expires?: Date) => ({
  httpOnly: true,
  secure: process.env.NODE_ENV === "production",
  sameSite: "lax" as const,
  path: "/",
  ...(expires ? { expires } : {}),
});
