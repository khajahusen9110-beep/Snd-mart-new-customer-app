// English app (Fluento): "Learn from anything".
// The learner sends a YouTube or article link, or a PDF, video or photo they uploaded to the private "en-study" bucket.
// Gemini reads it and writes a summary, key points, words, a quiz and questions for a tutor call, in simple
// English plus the learner's own language. The reply comes back at once with the study id; the reading runs in
// the background and the app watches the en_studies row until it is ready.
//
// Secrets (Supabase > Edge Functions > Secrets, pasted by the owner): GEMINI_API_KEY.
// Optional: GEMINI_MODEL (default gemini-3.8-flash), STUDY_PER_DAY (default 5).
// Deploy with verify_jwt on: only logged-in users can call it.
// YouTube is read through Gemini's own YouTube link support (public videos only); transcripts are never scraped.
// Uploaded files are deleted from storage and from Gemini as soon as they are read.
import { createClient, SupabaseClient } from "npm:@supabase/supabase-js@2";
import { encodeBase64 } from "jsr:@std/encoding@1/base64";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};
const GEMINI = "https://generativelanguage.googleapis.com";
const LANG_NAMES: Record<string, string> = {
  "kn-IN": "Kannada", "hi-IN": "Hindi", "te-IN": "Telugu", "ta-IN": "Tamil", "ml-IN": "Malayalam",
  "mr-IN": "Marathi", "bn-IN": "Bengali", "gu-IN": "Gujarati", "pa-IN": "Punjabi", "od-IN": "Odia",
};
const CEFR = ["Pre-A1", "A1", "A2", "B1", "B2", "C1", "C2"];
const MIME_BY_KIND: Record<string, string[]> = {
  pdf: ["application/pdf"],
  photo: ["image/jpeg", "image/png", "image/webp"],
  video: ["video/mp4", "video/3gpp", "video/webm", "video/quicktime"],
};
const INLINE_LIMIT = 14 * 1024 * 1024;

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { ...cors, "Content-Type": "application/json" } });
}

/** A public news or article page: https only, a real host name, never YouTube (that has its own kind). */
function cleanArticle(raw: string): string | null {
  let u: URL;
  try { u = new URL(raw.trim()); } catch { return null; }
  if (u.protocol !== "https:" && u.protocol !== "http:") return null;
  const host = u.hostname.toLowerCase();
  if (!host.includes(".") || /^[\d.]+$/.test(host) || host.includes(":") || host === "localhost" || host.endsWith(".local") || host.endsWith(".internal")) return null;
  if (/(^|\.)(youtube\.com|youtu\.be)$/.test(host)) return null;
  u.hash = "";
  return u.toString().slice(0, 1000);
}

/** Accepts youtube.com/watch, youtu.be, /shorts and /live links; returns a clean watch link or null. */
function cleanYouTube(raw: string): string | null {
  let u: URL;
  try { u = new URL(raw.trim()); } catch { return null; }
  if (u.protocol !== "https:" && u.protocol !== "http:") return null;
  const host = u.hostname.toLowerCase().replace(/^www\.|^m\./, "");
  let id: string | null = null;
  if (host === "youtu.be") id = u.pathname.slice(1).split("/")[0];
  else if (host === "youtube.com") {
    if (u.pathname === "/watch") id = u.searchParams.get("v");
    else { const m = u.pathname.match(/^\/(shorts|live|embed)\/([^/]+)/); if (m) id = m[2]; }
  }
  return id && /^[A-Za-z0-9_-]{6,20}$/.test(id) ? `https://www.youtube.com/watch?v=${id}` : null;
}

function prompt(lang: string, level: number) {
  const cefr = CEFR[Math.max(0, Math.min(6, level))];
  return `You are a patient English teacher for Indian learners. The learner's home language is ${lang}. Their English level is CEFR ${cefr}.
Read the material and reply with JSON only, in exactly this shape:
{"title": string, "summary_en": string, "summary_native": string,
 "points": [{"en": string, "native": string}],
 "words": [{"word": string, "meaning": string, "example": string}],
 "quiz": [{"q": string, "options": [string, string, string, string], "answer": number, "why": string}],
 "talk": [{"en": string, "native": string}]}
Rules:
- title: a short English title for the material, at most 6 words.
- summary_en: 4 to 6 short sentences in simple English that a ${cefr} learner can follow.
- summary_native: the same summary written in ${lang}, in ${lang} script, natural and friendly.
- points: 3 to 5 key points, each in simple English ("en") and in ${lang} ("native").
- words: 6 useful English words or phrases from the material. "meaning" is the meaning in ${lang} script; "example" is one simple English sentence about the material that uses the word.
- quiz: 5 multiple-choice questions about the material, in simple English, each with 4 options and exactly one right answer; "answer" is its index 0 to 3; "why" explains the right answer in ${lang} in one sentence. Mix where the right answer sits.
- talk: 4 open questions, easy to harder, that a tutor will ask in a speaking call so the learner explains the material in their own words; "en" is the question in simple English, "native" is the same question in ${lang} script.
- Never copy phone numbers, addresses, ID numbers or other personal details from the material.
- If the material cannot be read, or has nothing to learn from, reply {"error": "unreadable"}.`;
}

type Study = {
  title: string; summary_en: string; summary_native: string;
  points: { en: string; native: string }[];
  words: { word: string; meaning: string; example: string }[];
  quiz: { q: string; options: string[]; answer: number; why: string }[];
  talk: { en: string; native: string }[];
};

function cleanResult(raw: unknown): Study | null {
  const r = raw as Record<string, unknown>;
  if (!r || typeof r !== "object" || r.error) return null;
  const s = (v: unknown, n = 2000) => String(v ?? "").trim().slice(0, n);
  const arr = (v: unknown) => (Array.isArray(v) ? v : []);
  const quiz = arr(r.quiz).map((q: any) => ({
    q: s(q?.q, 300),
    options: arr(q?.options).slice(0, 4).map((o) => s(o, 160)),
    answer: Number(q?.answer),
    why: s(q?.why, 400),
  })).filter((q) => q.q && q.options.length === 4 && q.answer >= 0 && q.answer <= 3).slice(0, 8);
  const out: Study = {
    title: s(r.title, 80) || "Your study",
    summary_en: s(r.summary_en),
    summary_native: s(r.summary_native),
    points: arr(r.points).map((p: any) => ({ en: s(p?.en, 300), native: s(p?.native, 400) })).filter((p) => p.en).slice(0, 6),
    words: arr(r.words).map((w: any) => ({ word: s(w?.word, 60), meaning: s(w?.meaning, 120), example: s(w?.example, 240) })).filter((w) => w.word).slice(0, 8),
    quiz,
    talk: arr(r.talk).map((t: any) => (typeof t === "string" ? { en: s(t, 240), native: "" } : { en: s(t?.en, 240), native: s(t?.native, 300) }))
      .filter((t) => t.en).slice(0, 6),
  };
  return out.summary_en && out.quiz.length >= 3 ? out : null;
}

async function uploadToGemini(key: string, bytes: Uint8Array, mime: string): Promise<{ name: string; uri: string }> {
  const start = await fetch(`${GEMINI}/upload/v1beta/files`, {
    method: "POST",
    headers: {
      "x-goog-api-key": key, "X-Goog-Upload-Protocol": "resumable", "X-Goog-Upload-Command": "start",
      "X-Goog-Upload-Header-Content-Length": String(bytes.length), "X-Goog-Upload-Header-Content-Type": mime,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ file: { display_name: "fluento-study" } }),
  });
  const uploadUrl = start.headers.get("x-goog-upload-url");
  if (!start.ok || !uploadUrl) throw new Error(`gemini upload start ${start.status}`);
  const done = await fetch(uploadUrl, {
    method: "POST",
    headers: { "X-Goog-Upload-Offset": "0", "X-Goog-Upload-Command": "upload, finalize" },
    body: bytes,
  });
  if (!done.ok) throw new Error(`gemini upload ${done.status}`);
  let file = (await done.json()).file as { name: string; uri: string; state?: string };
  for (let i = 0; i < 45 && file.state === "PROCESSING"; i++) {
    await new Promise((r) => setTimeout(r, 2000));
    file = await (await fetch(`${GEMINI}/v1beta/${file.name}`, { headers: { "x-goog-api-key": key } })).json();
  }
  if (file.state && file.state !== "ACTIVE") throw new Error(`gemini file ${file.state}`);
  return { name: file.name, uri: file.uri };
}

async function readStudy(admin: SupabaseClient, id: string, req: {
  kind: string; youtube?: string; article?: string; path?: string; mime?: string; lang: string; level: number;
}) {
  const key = Deno.env.get("GEMINI_API_KEY")!;
  const model = Deno.env.get("GEMINI_MODEL") ?? "gemini-3.8-flash";
  let geminiFile: string | null = null;
  try {
    const parts: unknown[] = [];
    if (req.kind === "youtube") {
      parts.push({ file_data: { file_uri: req.youtube } });
    } else if (req.kind === "article") {
      parts.push({ text: `The material is the article at this link: ${req.article}` });
    } else {
      const { data, error } = await admin.storage.from("en-study").download(req.path!);
      if (error || !data) throw new Error("file missing");
      const bytes = new Uint8Array(await data.arrayBuffer());
      if (req.kind !== "video" && bytes.length <= INLINE_LIMIT) {
        parts.push({ inline_data: { mime_type: req.mime, data: encodeBase64(bytes) } });
      } else {
        const f = await uploadToGemini(key, bytes, req.mime!);
        geminiFile = f.name;
        parts.push({ file_data: { mime_type: req.mime, file_uri: f.uri } });
      }
    }
    parts.push({ text: prompt(LANG_NAMES[req.lang] ?? "Kannada", req.level) });
    const res = await fetch(`${GEMINI}/v1beta/models/${model}:generateContent`, {
      method: "POST",
      headers: { "x-goog-api-key": key, "Content-Type": "application/json" },
      body: JSON.stringify(req.kind === "article"
        // Gemini opens the page itself (URL context); our server never fetches outside links.
        ? { contents: [{ role: "user", parts }], tools: [{ url_context: {} }], generationConfig: { temperature: 0.4 } }
        : {
          contents: [{ role: "user", parts }],
          generationConfig: { responseMimeType: "application/json", temperature: 0.4, mediaResolution: "MEDIA_RESOLUTION_LOW" },
        }),
      signal: AbortSignal.timeout(130_000),
    });
    if (!res.ok) {
      const t = await res.text();
      console.error("gemini", res.status, t.slice(0, 400));
      const why = res.status === 400 && req.kind === "youtube"
        ? "This video can't be read. Only public YouTube videos work."
        : "Couldn't read this right now. Please try again.";
      throw new Error(why);
    }
    const out = await res.json();
    if (req.kind === "article") {
      const meta = out?.candidates?.[0]?.urlContextMetadata ?? out?.candidates?.[0]?.url_context_metadata;
      const statuses = (meta?.urlMetadata ?? meta?.url_metadata ?? []).map((m: any) => m?.urlRetrievalStatus ?? m?.url_retrieval_status);
      if (!statuses.length || !statuses.every((st: string) => st === "URL_RETRIEVAL_STATUS_SUCCESS")) {
        throw new Error("Couldn't open this page. Try a free news page that opens without login.");
      }
    }
    const text = out?.candidates?.[0]?.content?.parts?.map((p: { text?: string }) => p.text ?? "").join("") ?? "";
    let parsed: unknown = null;
    try { parsed = JSON.parse(text.replace(/^```(json)?|```$/g, "").trim()); } catch { /* handled below */ }
    const study = cleanResult(parsed);
    if (!study) throw new Error("Couldn't find anything to learn in this. Try a clearer file or another video.");
    await admin.from("en_studies").update({ status: "ready", title: study.title, result: study, updated_at: new Date().toISOString() }).eq("id", id);
  } catch (e) {
    const timedOut = e instanceof Error && (e.name === "TimeoutError" || e.name === "AbortError");
    const msg = timedOut ? "This took too long. Try a shorter video or a smaller file."
      : e instanceof Error && /^[A-Z][a-z]/.test(e.message) ? e.message
      : "Couldn't read this right now. Please try again.";
    console.error("study", id, e);
    await admin.from("en_studies").update({ status: "failed", error: msg, updated_at: new Date().toISOString() }).eq("id", id);
  } finally {
    if (req.path) await admin.storage.from("en-study").remove([req.path]).catch(() => {});
    if (geminiFile) await fetch(`${GEMINI}/v1beta/${geminiFile}`, { method: "DELETE", headers: { "x-goog-api-key": key } }).catch(() => {});
  }
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") return json({ error: "POST only" }, 405);
  if (!Deno.env.get("GEMINI_API_KEY")) return json({ error: "Learn from anything is not switched on yet.", code: "not_configured" }, 503);

  const jwt = req.headers.get("authorization")?.replace(/^Bearer\s+/i, "");
  if (!jwt) return json({ error: "Please log in first.", code: "login" }, 401);
  const admin = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
  const { data: userData, error: userError } = await admin.auth.getUser(jwt);
  if (userError || !userData.user) return json({ error: "Please log in again.", code: "login" }, 401);
  const userId = userData.user.id;

  const body = (await req.json().catch(() => ({}))) as Record<string, unknown>;
  const kind = String(body.kind ?? "");
  const lang = LANG_NAMES[String(body.help_language)] ? String(body.help_language) : "kn-IN";
  const level = Math.max(0, Math.min(6, Number(body.level) || 0));
  let youtube: string | undefined, path: string | undefined, mime: string | undefined;
  let article: string | undefined;
  if (kind === "youtube") {
    youtube = cleanYouTube(String(body.youtube_url ?? "")) ?? undefined;
    if (!youtube) return json({ error: "That doesn't look like a YouTube link.", code: "bad_link" }, 400);
  } else if (kind === "article") {
    article = cleanArticle(String(body.article_url ?? "")) ?? undefined;
    if (!article) return json({ error: "That doesn't look like a web page link.", code: "bad_link" }, 400);
  } else if (MIME_BY_KIND[kind]) {
    path = String(body.path ?? "");
    mime = String(body.mime ?? "");
    if (!path.startsWith(`${userId}/`) || path.includes("..")) return json({ error: "File not found.", code: "bad_file" }, 400);
    if (!MIME_BY_KIND[kind].includes(mime)) return json({ error: "This file type isn't supported.", code: "bad_type" }, 400);
  } else {
    return json({ error: "Choose a PDF, a link, a video or a photo.", code: "bad_kind" }, 400);
  }

  // A few studies a day for everyone while the feature is new.
  const perDay = Number(Deno.env.get("STUDY_PER_DAY") ?? "5");
  const since = new Date(Date.now() - 24 * 3600 * 1000).toISOString();
  const { count } = await admin.from("en_studies").select("id", { count: "exact", head: true }).eq("user_id", userId).gte("created_at", since);
  if ((count ?? 0) >= perDay) {
    if (path) await admin.storage.from("en-study").remove([path]).catch(() => {});
    return json({ error: `You can read ${perDay} things a day. Come back tomorrow.`, code: "limit" }, 429);
  }

  const title = String(body.title ?? "").replace(/[\u0000-\u001f]/g, "").slice(0, 80) || null;
  const { data: row, error } = await admin.from("en_studies").insert({
    user_id: userId, kind, title, source_url: youtube ?? article ?? null, help_language: lang, level, status: "reading",
  }).select("id").single();
  if (error || !row) return json({ error: "Couldn't start. Please try again.", code: "db" }, 500);

  // @ts-ignore EdgeRuntime is provided by Supabase
  EdgeRuntime.waitUntil(readStudy(admin, row.id, { kind, youtube, article, path, mime, lang, level }));
  return json({ id: row.id, status: "reading" });
});
