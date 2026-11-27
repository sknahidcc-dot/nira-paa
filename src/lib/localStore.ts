export type MemoryCategory = 'FACT' | 'PREFERENCE' | 'PROJECT';

export interface LocalMemory {
  id: string;
  category: MemoryCategory;
  content: string;
  keywords: string;
  createdAt: number;
}

export interface LocalChatMessage {
  id: string;
  isUser: boolean;
  text: string;
  sources?: Array<{ title: string; url: string }>;
  createdAt: number;
}

const MEMORIES_KEY = 'nira_local_memories_v1';
const MESSAGES_KEY = 'nira_local_messages_v1';

export function loadMemories(): LocalMemory[] {
  try {
    const raw = localStorage.getItem(MEMORIES_KEY);
    return raw ? (JSON.parse(raw) as LocalMemory[]) : [];
  } catch {
    return [];
  }
}

export function saveMemories(items: LocalMemory[]): void {
  localStorage.setItem(MEMORIES_KEY, JSON.stringify(items));
}

export function retrieveRelevantMemories(query: string, all: LocalMemory[], max = 5): LocalMemory[] {
  if (all.length === 0) return [];
  const tokens = query
    .toLowerCase()
    .split(/[\s,।?!.;:]+/)
    .filter((t) => t.length >= 2);
  return [...all]
    .map((mem) => {
      const hay = `${mem.content} ${mem.keywords}`.toLowerCase();
      const score = tokens.reduce((acc, tok) => acc + (hay.includes(tok) ? 1 : 0), 0);
      return { mem, score };
    })
    .sort((a, b) => b.score - a.score)
    .slice(0, max)
    .map((entry) => entry.mem);
}

export function loadMessages(): LocalChatMessage[] {
  try {
    const raw = localStorage.getItem(MESSAGES_KEY);
    return raw ? (JSON.parse(raw) as LocalChatMessage[]) : [];
  } catch {
    return [];
  }
}

export function saveMessages(items: LocalChatMessage[]): void {
  localStorage.setItem(MESSAGES_KEY, JSON.stringify(items.slice(-80)));
}
