import express, { Request, Response } from 'express';
import { createServer as createViteServer } from 'vite';
import fs from 'fs';
import path from 'path';
import { fileURLToPath } from 'url';
import dotenv from 'dotenv';
import JSZip from 'jszip';
import { FunctionDeclaration, GoogleGenAI, Type } from '@google/genai';

dotenv.config();

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT_DIR = path.resolve(__dirname);

const PORT = 3000;

const ai = new GoogleGenAI({
  apiKey: process.env.GEMINI_API_KEY,
  httpOptions: {
    headers: {
      'User-Agent': 'aistudio-build',
    },
  },
});

const ANDROID_TOP_FILES = [
  'settings.gradle.kts',
  'build.gradle.kts',
  'gradle.properties',
  'gradlew',
  'gradlew.bat',
  'README.md',
  '.gitignore',
];

const ANDROID_TOP_DIRS = ['app', 'gradle', '.github'];

function collectAndroidFiles(): string[] {
  const results: string[] = [];

  for (const file of ANDROID_TOP_FILES) {
    const abs = path.resolve(ROOT_DIR, file);
    if (fs.existsSync(abs) && fs.statSync(abs).isFile()) {
      results.push(file);
    }
  }

  function walk(relDir: string) {
    const absDir = path.resolve(ROOT_DIR, relDir);
    if (!fs.existsSync(absDir) || !fs.statSync(absDir).isDirectory()) return;
    const entries = fs.readdirSync(absDir, { withFileTypes: true });
    for (const entry of entries) {
      if (entry.name === 'build' || entry.name === '.gradle') continue;
      const nextRel = path.posix.join(relDir, entry.name);
      if (entry.isDirectory()) {
        walk(nextRel);
      } else if (entry.isFile()) {
        results.push(nextRel);
      }
    }
  }

  for (const dir of ANDROID_TOP_DIRS) {
    walk(dir);
  }

  return results.sort();
}

const listCalendarEventsTool: FunctionDeclaration = {
  name: 'listCalendarEvents',
  description:
    'List upcoming events from the user primary Google Calendar for a date range. Use when the user asks about their schedule, meetings, or calendar.',
  parameters: {
    type: Type.OBJECT,
    properties: {
      timeMinIso: {
        type: Type.STRING,
        description: 'ISO-8601 start timestamp, e.g. 2026-11-27T00:00:00Z',
      },
      timeMaxIso: {
        type: Type.STRING,
        description: 'ISO-8601 end timestamp, e.g. 2026-12-04T23:59:59Z',
      },
    },
  },
};

const createCalendarEventTool: FunctionDeclaration = {
  name: 'createCalendarEvent',
  description:
    'Propose creating a new Google Calendar event. Requires explicit user confirmation in the UI before executing.',
  parameters: {
    type: Type.OBJECT,
    properties: {
      summary: {
        type: Type.STRING,
        description: 'Event title',
      },
      startIso: {
        type: Type.STRING,
        description: 'ISO-8601 start datetime with timezone offset, e.g. 2026-11-28T10:00:00+06:00',
      },
      endIso: {
        type: Type.STRING,
        description: 'ISO-8601 end datetime with timezone offset, e.g. 2026-11-28T11:00:00+06:00',
      },
      description: {
        type: Type.STRING,
        description: 'Optional notes for the event',
      },
    },
    required: ['summary', 'startIso', 'endIso'],
  },
};

const deleteCalendarEventTool: FunctionDeclaration = {
  name: 'deleteCalendarEvent',
  description:
    'Propose deleting an existing Google Calendar event by ID and title. Requires explicit user confirmation.',
  parameters: {
    type: Type.OBJECT,
    properties: {
      eventId: {
        type: Type.STRING,
        description: 'The Google Calendar event ID',
      },
      summary: {
        type: Type.STRING,
        description: 'Human-readable event title for confirmation',
      },
    },
    required: ['eventId', 'summary'],
  },
};

interface ChatHistoryTurn {
  isUser: boolean;
  text: string;
}

interface MemoryInput {
  category: string;
  content: string;
}

async function fetchPrimaryCalendarEvents(
  bearerHeader: string,
  timeMinIso?: string,
  timeMaxIso?: string
) {
  const params = new URLSearchParams({
    singleEvents: 'true',
    orderBy: 'startTime',
    maxResults: '15',
    timeMin: timeMinIso || new Date().toISOString(),
  });
  if (timeMaxIso) {
    params.set('timeMax', timeMaxIso);
  }
  const resp = await fetch(
    `https://www.googleapis.com/calendar/v3/calendars/primary/events?${params.toString()}`,
    {
      headers: { Authorization: bearerHeader },
    }
  );
  if (!resp.ok) {
    const errText = await resp.text();
    throw new Error(`Calendar API error ${resp.status}: ${errText}`);
  }
  const data = (await resp.json()) as {
    items?: Array<{
      id?: string;
      summary?: string;
      start?: { dateTime?: string; date?: string };
      end?: { dateTime?: string; date?: string };
      location?: string;
    }>;
  };
  return (data.items || []).map((ev) => ({
    id: ev.id || '',
    summary: ev.summary || '(শিরোনামহীন ইভেন্ট)',
    start: ev.start?.dateTime || ev.start?.date || '',
    end: ev.end?.dateTime || ev.end?.date || '',
    location: ev.location || '',
  }));
}

async function startServer() {
  const app = express();
  app.use(express.json({ limit: '1mb' }));

  app.get('/api/android/files', (_req: Request, res: Response) => {
    const files = collectAndroidFiles().map((relPath) => {
      const stat = fs.statSync(path.resolve(ROOT_DIR, relPath));
      return { path: relPath, size: stat.size };
    });
    res.json({ files });
  });

  app.get('/api/android/file', (req: Request, res: Response) => {
    const requested = typeof req.query.path === 'string' ? req.query.path : '';
    const allowedFiles = new Set(collectAndroidFiles());
    if (!allowedFiles.has(requested)) {
      res.status(404).json({ error: 'Requested Android source file not found.' });
      return;
    }
    const resolved = path.resolve(ROOT_DIR, requested);
    if (!resolved.startsWith(ROOT_DIR + path.sep)) {
      res.status(403).json({ error: 'Access denied.' });
      return;
    }
    const content = fs.readFileSync(resolved, 'utf-8');
    res.json({ path: requested, content });
  });

  app.get('/api/android/download-zip', async (_req: Request, res: Response) => {
    try {
      const zip = new JSZip();
      const files = collectAndroidFiles();
      for (const relPath of files) {
        const abs = path.resolve(ROOT_DIR, relPath);
        const content = fs.readFileSync(abs);
        zip.file(relPath, content, {
          unixPermissions: relPath === 'gradlew' ? '755' : '644',
        });
      }
      const buffer = await zip.generateAsync({
        type: 'nodebuffer',
        compression: 'DEFLATE',
        compressionOptions: { level: 6 },
      });
      res.setHeader('Content-Type', 'application/zip');
      res.setHeader('Content-Disposition', 'attachment; filename="nira-android-project.zip"');
      res.send(buffer);
    } catch (err) {
      console.error('ZIP export failed:', err);
      res.status(500).json({ error: 'ZIP ফাইল তৈরি করা যায়নি।' });
    }
  });

  app.post('/api/nira/chat', async (req: Request, res: Response) => {
    if (!process.env.GEMINI_API_KEY) {
      res.status(500).json({
        error: 'সার্ভারে GEMINI_API_KEY সেট করা নেই। Settings > Secrets থেকে যোগ করুন।',
      });
      return;
    }

    const { message, history = [], memories = [] } = req.body as {
      message?: string;
      history?: ChatHistoryTurn[];
      memories?: MemoryInput[];
    };

    if (!message || typeof message !== 'string' || !message.trim()) {
      res.status(400).json({ error: 'অনুগ্রহ করে একটি বার্তা লিখুন।' });
      return;
    }

    const authHeader = req.headers.authorization;
    const nowIso = new Date().toISOString();

    const memoryText =
      memories.length > 0
        ? memories.map((m) => `- [${m.category}] ${m.content}`).join('\n')
        : 'কোনো স্থানীয় মেমোরি নেই।';

    const systemInstruction = `তুমি NIRA (নীরা) — ব্যবহারকারীর স্নেহশীল, বুদ্ধিমান ও নির্ভরযোগ্য বাংলা-প্রথম ব্যক্তিগত AI সহকারী।
বর্তমান সময় (UTC): ${nowIso} (বাংলাদেশ সময় +06:00)।

ব্যবহারকারীর প্রাসঙ্গিক স্থানীয় মেমোরি:
${memoryText}

নিয়মাবলি:
1. স্বাভাবিক, আন্তরিক ও পরিষ্কার বাংলায় (অথবা ব্যবহারকারী ইংরেজি বললে ইংরেজিতে) উত্তর দাও।
2. সাম্প্রতিক খবর, আবহাওয়া বা লাইভ তথ্য চাইলে Google Search grounding ব্যবহার করো এবং কেবল বাস্তব উৎস উল্লেখ করো। কখনোই ভুয়া লিংক বা অসত্য তথ্য বানাবে না।
3. ব্যবহারকারী তার ক্যালেন্ডার বা মিটিং সম্পর্কে জানতে চাইলে listCalendarEvents টুল ব্যবহার করো।
4. ব্যবহারকারী নতুন ইভেন্ট যোগ করতে বা মুছতে বললে createCalendarEvent বা deleteCalendarEvent টুল কল করো — অ্যাপ নিজে ব্যবহারকারীর নিশ্চিতকরণ নিয়ে কাজটি করবে।`;

    const contents: Array<{ role: 'user' | 'model'; parts: Array<Record<string, unknown>> }> = [];
    for (const turn of history.slice(-10)) {
      if (turn.text?.trim()) {
        contents.push({
          role: turn.isUser ? 'user' : 'model',
          parts: [{ text: turn.text }],
        });
      }
    }
    contents.push({
      role: 'user',
      parts: [{ text: message.trim() }],
    });

    const tools = [
      { googleSearch: {} },
      {
        functionDeclarations: [
          listCalendarEventsTool,
          createCalendarEventTool,
          deleteCalendarEventTool,
        ],
      },
    ];

    try {
      const response1 = await ai.models.generateContent({
        model: 'gemini-4-hydrogen',
        contents,
        config: {
          systemInstruction,
          tools,
          toolConfig: { includeServerSideToolInvocations: true },
        },
      });

      const functionCalls = response1.functionCalls || [];
      const previousContent = response1.candidates?.[0]?.content;

      // Check for mutating calendar proposal first (never auto-mutate!)
      const mutateCall = functionCalls.find(
        (fc) => fc.name === 'createCalendarEvent' || fc.name === 'deleteCalendarEvent'
      );
      if (mutateCall) {
        const args = (mutateCall.args || {}) as Record<string, string>;
        const pendingCalendarAction =
          mutateCall.name === 'createCalendarEvent'
            ? {
                type: 'CREATE' as const,
                summary: args.summary || 'নতুন ইভেন্ট',
                startIso: args.startIso || '',
                endIso: args.endIso || '',
                description: args.description || '',
              }
            : {
                type: 'DELETE' as const,
                eventId: args.eventId || '',
                summary: args.summary || 'ক্যালেন্ডার ইভেন্ট',
              };

        const promptText =
          pendingCalendarAction.type === 'CREATE'
            ? `আমি আপনার Google Calendar-এ "${pendingCalendarAction.summary}" ইভেন্টটি যোগ করার প্রস্তাব প্রস্তুত করেছি। নিশ্চিত করতে নিচের ডায়ালগে অনুমোদন দিন।`
            : `আমি আপনার Google Calendar থেকে "${pendingCalendarAction.summary}" ইভেন্টটি মুছে ফেলার জন্য আপনার নিশ্চিতকরণ চাইছি।`;

        res.json({
          reply: promptText,
          sources: [],
          pendingCalendarAction,
        });
        return;
      }

      // Handle read-only listCalendarEvents tool call
      const listCall = functionCalls.find((fc) => fc.name === 'listCalendarEvents');
      if (listCall && previousContent) {
        let toolResult: Record<string, unknown>;
        if (!authHeader || !authHeader.startsWith('Bearer ')) {
          toolResult = {
            error:
              'Google Calendar এখনো সংযুক্ত করা হয়নি। ব্যবহারকারীকে Google Calendar প্যানেলে গিয়ে Sign in with Google করতে বলুন।',
          };
        } else {
          try {
            const args = (listCall.args || {}) as Record<string, string>;
            const events = await fetchPrimaryCalendarEvents(
              authHeader,
              args.timeMinIso,
              args.timeMaxIso
            );
            toolResult = { events };
          } catch (calErr) {
            toolResult = {
              error:
                calErr instanceof Error
                  ? calErr.message
                  : 'Google Calendar থেকে ইভেন্ট পড়া যায়নি।',
            };
          }
        }

        const response2 = await ai.models.generateContent({
          model: 'gemini-4-hydrogen',
          contents: [
            ...contents,
            previousContent,
            {
              role: 'user',
              parts: [
                {
                  functionResponse: {
                    id: listCall.id,
                    name: 'listCalendarEvents',
                    response: toolResult,
                  },
                },
              ],
            },
          ],
          config: {
            systemInstruction,
            tools,
            toolConfig: { includeServerSideToolInvocations: true },
          },
        });

        res.json({
          reply: response2.text || 'ক্যালেন্ডারের তথ্য বিশ্লেষণ করা হয়েছে।',
          sources: extractGroundingSources(response2),
        });
        return;
      }

      res.json({
        reply: response1.text || 'দুঃখিত, এই মুহূর্তে উত্তর তৈরি করা যায়নি।',
        sources: extractGroundingSources(response1),
      });
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : String(err);
      console.error('Gemini API error:', msg);
      if (msg.includes('429') || msg.includes('RESOURCE_EXHAUSTED')) {
        res.status(429).json({ error: 'Gemini-এর Free Tier সীমা শেষ হয়েছে।' });
      } else if (msg.includes('403') || msg.includes('API_KEY_INVALID')) {
        res.status(401).json({ error: 'API Key সঠিক নয়। Settings > Secrets যাচাই করুন।' });
      } else {
        res.status(502).json({ error: 'এই AI Provider বর্তমানে কাজ করছে না।' });
      }
    }
  });

  if (process.env.NODE_ENV !== 'production') {
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.resolve(ROOT_DIR, 'dist');
    app.use(express.static(distDir));
    app.get('*', (_req: Request, res: Response) => {
      res.sendFile(path.resolve(distDir, 'index.html'));
    });
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`NIRA studio server listening on http://0.0.0.0:${PORT}`);
  });
}

function extractGroundingSources(response: {
  candidates?: Array<{
    groundingMetadata?: {
      groundingChunks?: Array<{ web?: { uri?: string; title?: string } }>;
    };
  }>;
}) {
  const chunks = response.candidates?.[0]?.groundingMetadata?.groundingChunks || [];
  const seen = new Set<string>();
  const sources: Array<{ title: string; url: string }> = [];
  for (const chunk of chunks) {
    const uri = chunk.web?.uri;
    if (uri && !seen.has(uri)) {
      seen.add(uri);
      sources.push({
        title: chunk.web?.title || uri,
        url: uri,
      });
    }
  }
  return sources;
}

startServer();
