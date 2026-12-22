// Proxy verso il backend Spring Boot: il browser non vede mai le credenziali né l'URL interno,
// e non serve CORS. Timeout ed errori di rete diventano ProblemDetail leggibili dalla UI.

import type { NextRequest } from "next/server";

const BACKEND = process.env.PM_API_URL ?? "http://localhost:8080";
const USER = process.env.PM_API_USER ?? "admin";
const PASSWORD = process.env.PM_API_PASSWORD ?? "admin-dev";
const TIMEOUT_MS = 15_000;

type Ctx = { params: Promise<{ path: string[] }> };

async function forward(req: NextRequest, ctx: Ctx): Promise<Response> {
  const { path } = await ctx.params;
  if (path.some((seg) => seg === ".." || seg.includes("/"))) {
    return problem(400, "Percorso non valido");
  }
  const target = `${BACKEND}/api/v1/${path.map(encodeURIComponent).join("/")}${req.nextUrl.search}`;
  const headers = new Headers({
    Authorization: "Basic " + Buffer.from(`${USER}:${PASSWORD}`).toString("base64"),
    Accept: "application/json",
  });
  const ct = req.headers.get("content-type");
  if (ct) headers.set("Content-Type", ct);

  const hasBody = req.method !== "GET" && req.method !== "HEAD";
  try {
    const res = await fetch(target, {
      method: req.method,
      headers,
      body: hasBody ? await req.arrayBuffer() : undefined,
      signal: AbortSignal.timeout(TIMEOUT_MS),
      cache: "no-store",
    });
    const out = new Headers();
    const rct = res.headers.get("content-type");
    if (rct) out.set("Content-Type", rct);
    return new Response(res.status === 204 ? null : await res.arrayBuffer(), { status: res.status, headers: out });
  } catch (e) {
    const timeout = e instanceof DOMException && e.name === "TimeoutError";
    return timeout
      ? problem(504, "Il motore di calcolo non ha risposto entro 15 secondi.")
      : problem(503, `Backend non raggiungibile su ${BACKEND}. Avvialo con: cd backend; .\\mvnw.cmd spring-boot:run`);
  }
}

function problem(status: number, detail: string): Response {
  return Response.json({ status, title: "Errore di comunicazione", detail }, {
    status,
    headers: { "Content-Type": "application/problem+json" },
  });
}

export const GET = forward;
export const POST = forward;
export const PUT = forward;
export const DELETE = forward;
