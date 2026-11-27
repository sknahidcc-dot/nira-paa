import { useEffect, useRef, useState } from 'react';
import {
  Calendar,
  Download,
  ExternalLink,
  LogOut,
  Mic,
  Plus,
  Send,
  Square,
  Trash2,
  Volume2,
  VolumeX,
} from 'lucide-react';
import { User } from 'firebase/auth';
import {
  getAccessToken,
  googleSignIn,
  initAuth,
  logout,
} from './lib/firebaseAuth';
import {
  CalendarEvent,
  createCalendarEvent,
  deleteCalendarEvent,
  listUpcomingCalendarEvents,
  PendingCalendarAction,
} from './lib/calendarApi';
import {
  loadMemories,
  loadMessages,
  LocalChatMessage,
  LocalMemory,
  MemoryCategory,
  retrieveRelevantMemories,
  saveMemories,
  saveMessages,
} from './lib/localStore';
import { NiraOrbWeb, WebAgentStatus } from './components/NiraOrbWeb';
import { ConfirmModal } from './components/ConfirmModal';
import { GoogleSignInButton } from './components/GoogleSignInButton';
import { AndroidBuildHub } from './components/AndroidBuildHub';

type ActiveTab = 'assistant' | 'calendar' | 'memory' | 'android';

interface SpeechRecognitionInstance {
  lang: string;
  interimResults: boolean;
  maxAlternatives: number;
  onresult: ((event: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void) | null;
  onerror: (() => void) | null;
  onend: (() => void) | null;
  start: () => void;
  stop: () => void;
}

export default function App() {
  const [activeTab, setActiveTab] = useState<ActiveTab>('assistant');
  const [status, setStatus] = useState<WebAgentStatus>('প্রস্তুত');
  const [messages, setMessages] = useState<LocalChatMessage[]>(() => loadMessages());
  const [memories, setMemories] = useState<LocalMemory[]>(() => loadMemories());
  const [inputText, setInputText] = useState('');
  const [autoSpeak, setAutoSpeak] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  // Google Calendar & Firebase Auth state (access token stored strictly in memory)
  const [needsAuth, setNeedsAuth] = useState(true);
  const [user, setUser] = useState<User | null>(null);
  const [isLoggingIn, setIsLoggingIn] = useState(false);
  const [calendarEvents, setCalendarEvents] = useState<CalendarEvent[]>([]);
  const [loadingCalendar, setLoadingCalendar] = useState(false);

  // New calendar event form
  const [newEventTitle, setNewEventTitle] = useState('');
  const [newEventDate, setNewEventDate] = useState('');
  const [newEventStartTime, setNewEventStartTime] = useState('10:00');
  const [newEventEndTime, setNewEventEndTime] = useState('11:00');

  // Confirmation modal state for Calendar mutations & Memory wipe
  const [pendingCalendar, setPendingCalendar] = useState<PendingCalendarAction | null>(null);
  const [calendarActionBusy, setCalendarActionBusy] = useState(false);
  const [confirmClearAll, setConfirmClearAll] = useState(false);

  // Memory form
  const [memContent, setMemContent] = useState('');
  const [memKeywords, setMemKeywords] = useState('');
  const [memCategory, setMemCategory] = useState<MemoryCategory>('FACT');
  const [memSearch, setMemSearch] = useState('');

  const chatEndRef = useRef<HTMLDivElement | null>(null);
  const recognitionRef = useRef<SpeechRecognitionInstance | null>(null);

  useEffect(() => {
    const unsubscribe = initAuth(
      async (signedInUser, token) => {
        setUser(signedInUser);
        setNeedsAuth(false);
        await refreshCalendar(token);
      },
      () => {
        setUser(null);
        setNeedsAuth(true);
        setCalendarEvents([]);
      }
    );
    return () => unsubscribe();
  }, []);

  useEffect(() => {
    saveMessages(messages);
    chatEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages]);

  useEffect(() => {
    saveMemories(memories);
  }, [memories]);

  const refreshCalendar = async (tokenOverride?: string) => {
    const token = tokenOverride || (await getAccessToken());
    if (!token) {
      setNeedsAuth(true);
      return;
    }
    setLoadingCalendar(true);
    try {
      const list = await listUpcomingCalendarEvents(token);
      setCalendarEvents(list);
    } catch {
      setErrorMsg('Google Calendar ইভেন্ট লোড করা যায়নি।');
    } finally {
      setLoadingCalendar(false);
    }
  };

  const handleGoogleLogin = async () => {
    setIsLoggingIn(true);
    setErrorMsg(null);
    try {
      const res = await googleSignIn();
      if (res) {
        setUser(res.user);
        setNeedsAuth(false);
        await refreshCalendar(res.accessToken);
      }
    } catch {
      setErrorMsg('Google সাইন-ইন সম্পন্ন হয়নি।');
    } finally {
      setIsLoggingIn(false);
    }
  };

  const handleLogout = async () => {
    await logout();
    setUser(null);
    setNeedsAuth(true);
    setCalendarEvents([]);
  };

  const speakBengali = (text: string) => {
    if (!autoSpeak || typeof window === 'undefined' || !('speechSynthesis' in window)) return;
    window.speechSynthesis.cancel();
    const utterance = new SpeechSynthesisUtterance(text);
    const voices = window.speechSynthesis.getVoices();
    const bnVoice =
      voices.find((v) => v.lang.startsWith('bn') && v.name.toLowerCase().includes('female')) ||
      voices.find((v) => v.lang.startsWith('bn'));
    if (bnVoice) utterance.voice = bnVoice;
    utterance.lang = 'bn-BD';
    utterance.rate = 0.96;
    utterance.onstart = () => setStatus('বলছি...');
    utterance.onend = () => setStatus('প্রস্তুত');
    window.speechSynthesis.speak(utterance);
  };

  const stopSpeakingOrListening = () => {
    recognitionRef.current?.stop();
    if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
      window.speechSynthesis.cancel();
    }
    setStatus('প্রস্তুত');
  };

  const startVoiceInput = () => {
    const win = window as unknown as {
      SpeechRecognition?: new () => SpeechRecognitionInstance;
      webkitSpeechRecognition?: new () => SpeechRecognitionInstance;
    };
    const Rec = win.SpeechRecognition || win.webkitSpeechRecognition;
    if (!Rec) {
      setErrorMsg('এই ব্রাউজারে স্পিচ রিকগনিশন সমর্থিত নয়।');
      return;
    }
    stopSpeakingOrListening();
    setErrorMsg(null);
    const rec = new Rec();
    rec.lang = 'bn-BD';
    rec.interimResults = false;
    rec.maxAlternatives = 1;
    rec.onresult = (ev) => {
      const transcript = ev.results[0]?.[0]?.transcript?.trim();
      setStatus('প্রস্তুত');
      if (transcript) {
        void sendMessage(transcript);
      }
    };
    rec.onerror = () => {
      setStatus('প্রস্তুত');
      setErrorMsg('ভয়েস শোনা যায়নি, আবার চেষ্টা করুন।');
    };
    rec.onend = () => {
      setStatus((prev) => (prev === 'শুনছি...' ? 'প্রস্তুত' : prev));
    };
    recognitionRef.current = rec;
    setStatus('শুনছি...');
    rec.start();
  };

  const sendMessage = async (rawText?: string) => {
    const text = (rawText ?? inputText).trim();
    if (!text) return;
    if (!rawText) setInputText('');
    setErrorMsg(null);

    const userMsg: LocalChatMessage = {
      id: `${Date.now()}_u`,
      isUser: true,
      text,
      createdAt: Date.now(),
    };
    const nextHistory = [...messages, userMsg];
    setMessages(nextHistory);
    setStatus('ভাবছি...');

    try {
      const relevantMemories = retrieveRelevantMemories(text, memories, 5);
      const token = await getAccessToken();
      const headers: Record<string, string> = {
        'Content-Type': 'application/json',
      };
      if (token) {
        headers.Authorization = `Bearer ${token}`;
      }

      const resp = await fetch('/api/nira/chat', {
        method: 'POST',
        headers,
        body: JSON.stringify({
          message: text,
          history: nextHistory.slice(-10).map((m) => ({ isUser: m.isUser, text: m.text })),
          memories: relevantMemories.map((m) => ({ category: m.category, content: m.content })),
        }),
      });

      const data = (await resp.json()) as {
        reply?: string;
        sources?: Array<{ title: string; url: string }>;
        pendingCalendarAction?: PendingCalendarAction;
        error?: string;
      };

      if (!resp.ok) {
        throw new Error(data.error || 'সার্ভার থেকে উত্তর পাওয়া যায়নি।');
      }

      const replyText = data.reply || 'উত্তর তৈরি করা হয়েছে।';
      const botMsg: LocalChatMessage = {
        id: `${Date.now()}_a`,
        isUser: false,
        text: replyText,
        sources: data.sources || [],
        createdAt: Date.now(),
      };
      setMessages((prev) => [...prev, botMsg]);
      setStatus('প্রস্তুত');

      if (data.pendingCalendarAction) {
        setPendingCalendar(data.pendingCalendarAction);
      }

      speakBengali(replyText);
    } catch (err) {
      setStatus('প্রস্তুত');
      setErrorMsg(err instanceof Error ? err.message : 'সংযোগ ব্যর্থ হয়েছে।');
    }
  };

  const executeConfirmedCalendarAction = async () => {
    if (!pendingCalendar) return;
    const token = await getAccessToken();
    if (!token) {
      setPendingCalendar(null);
      setNeedsAuth(true);
      setErrorMsg('Google Calendar-এ কাজটি করতে আগে Sign in with Google করুন।');
      return;
    }

    setCalendarActionBusy(true);
    try {
      if (pendingCalendar.type === 'CREATE') {
        const created = await createCalendarEvent(token, {
          summary: pendingCalendar.summary,
          startIso: pendingCalendar.startIso || new Date().toISOString(),
          endIso: pendingCalendar.endIso || new Date(Date.now() + 3600000).toISOString(),
          description: pendingCalendar.description,
        });
        setMessages((prev) => [
          ...prev,
          {
            id: `${Date.now()}_cal`,
            isUser: false,
            text: `আপনার Google Calendar-এ "${created.summary}" ইভেন্টটি সফলভাবে যোগ করা হয়েছে।`,
            createdAt: Date.now(),
          },
        ]);
      } else if (pendingCalendar.type === 'DELETE' && pendingCalendar.eventId) {
        await deleteCalendarEvent(token, pendingCalendar.eventId);
        setMessages((prev) => [
          ...prev,
          {
            id: `${Date.now()}_cal`,
            isUser: false,
            text: `Google Calendar থেকে "${pendingCalendar.summary}" ইভেন্টটি মুছে ফেলা হয়েছে।`,
            createdAt: Date.now(),
          },
        ]);
      }
      setPendingCalendar(null);
      await refreshCalendar(token);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'ক্যালেন্ডার আপডেট করা যায়নি।');
    } finally {
      setCalendarActionBusy(false);
    }
  };

  const proposeManualEventCreate = () => {
    if (!newEventTitle.trim() || !newEventDate) return;
    const startIso = `${newEventDate}T${newEventStartTime}:00+06:00`;
    const endIso = `${newEventDate}T${newEventEndTime}:00+06:00`;
    setPendingCalendar({
      type: 'CREATE',
      summary: newEventTitle.trim(),
      startIso,
      endIso,
    });
  };

  const addLocalMemory = () => {
    if (!memContent.trim()) return;
    const item: LocalMemory = {
      id: `${Date.now()}`,
      category: memCategory,
      content: memContent.trim(),
      keywords: memKeywords.trim(),
      createdAt: Date.now(),
    };
    setMemories((prev) => [item, ...prev]);
    setMemContent('');
    setMemKeywords('');
  };

  const filteredMemories = memories.filter((m) => {
    const q = memSearch.trim().toLowerCase();
    if (!q) return true;
    return m.content.toLowerCase().includes(q) || m.keywords.toLowerCase().includes(q);
  });

  return (
    <div className="min-h-screen bg-[#0A0D0C] text-[#E6ECE9] flex flex-col">
      {/* 3-Zone Top Bar Contract */}
      <header className="sticky top-0 z-30 border-b border-[#1E2723] bg-[#0A0D0C]/90 backdrop-blur-md">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 h-16 flex items-center justify-between gap-8">
          <button
            type="button"
            onClick={() => setActiveTab('assistant')}
            className="text-xl font-bold tracking-tight text-[#E6ECE9] whitespace-nowrap shrink-0 font-display"
          >
            NIRA
          </button>

          <nav className="flex items-center gap-5 sm:gap-7 overflow-x-auto text-sm font-medium">
            {(
              [
                ['assistant', 'সহকারী'],
                ['calendar', 'ক্যালেন্ডার'],
                ['memory', 'মেমোরি'],
                ['android', 'Android APK'],
              ] as const
            ).map(([id, label]) => (
              <button
                key={id}
                type="button"
                onClick={() => setActiveTab(id)}
                className={`py-1 border-b-2 transition-colors whitespace-nowrap shrink-0 ${
                  activeTab === id
                    ? 'border-emerald-500 text-emerald-400'
                    : 'border-transparent text-[#96A59D] hover:text-[#E6ECE9]'
                }`}
              >
                {label}
              </button>
            ))}
          </nav>

          <a
            href="/api/android/download-zip"
            className="hidden sm:inline-flex items-center gap-2 px-4 py-2 text-xs font-semibold rounded-lg bg-emerald-500 text-[#0A0D0C] hover:bg-emerald-400 transition-colors whitespace-nowrap shrink-0"
          >
            <Download className="w-3.5 h-3.5" />
            <span>Download Android ZIP</span>
          </a>
        </div>
      </header>

      <main className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 py-6 sm:py-8">
        {errorMsg && (
          <div className="mb-6 rounded-xl border border-amber-500/40 bg-amber-500/10 px-4 py-3 text-sm text-amber-200 flex items-center justify-between gap-4">
            <span>{errorMsg}</span>
            <button
              type="button"
              onClick={() => setErrorMsg(null)}
              className="text-xs underline whitespace-nowrap shrink-0"
            >
              ঠিক আছে
            </button>
          </div>
        )}

        {activeTab === 'assistant' && (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-stretch">
            {/* Left Conversation Workspace */}
            <section className="lg:col-span-8 rounded-2xl bg-[#121715] border border-[#25302B] flex flex-col min-h-[600px]">
              <div className="px-5 py-4 border-b border-[#25302B] flex items-center justify-between gap-4">
                <div className="flex items-center gap-4">
                  <NiraOrbWeb status={status} />
                  <div>
                    <h1 className="text-lg font-semibold text-[#E6ECE9]">
                      নীরা — ব্যক্তিগত সহকারী
                    </h1>
                    <p className="text-xs text-[#96A59D]">
                      অবস্থা: <span className="text-emerald-400">{status}</span>
                      {' · '}স্থানীয় মেমোরি: <span className="tabular-nums">{memories.length}</span>
                      {' · '}ক্যালেন্ডার: {needsAuth ? 'সংযুক্ত নয়' : 'সংযুক্ত'}
                    </p>
                  </div>
                </div>

                <button
                  type="button"
                  onClick={() => setAutoSpeak((prev) => !prev)}
                  className="min-h-[40px] px-3 rounded-lg border border-[#25302B] text-xs text-[#C6D1CB] hover:bg-[#19201D] inline-flex items-center gap-1.5 whitespace-nowrap shrink-0"
                >
                  {autoSpeak ? (
                    <>
                      <Volume2 className="w-3.5 h-3.5 text-emerald-400" />
                      <span>ভয়েস চালু</span>
                    </>
                  ) : (
                    <>
                      <VolumeX className="w-3.5 h-3.5 text-[#96A59D]" />
                      <span>ভয়েস বন্ধ</span>
                    </>
                  )}
                </button>
              </div>

              <div className="flex-1 p-5 space-y-4 overflow-y-auto max-h-[460px]">
                {messages.length === 0 ? (
                  <div className="space-y-4 py-6">
                    <p className="text-sm text-[#96A59D] leading-relaxed max-w-xl">
                      আপনি বাংলায় বা ইংরেজিতে কথা বলতে বা লিখতে পারেন। যেমন:
                    </p>
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                      {[
                        'নীরা, আজকের গুরুত্বপূর্ণ খবরগুলো বলো তো।',
                        'আমার Google Calendar-এ সামনে কী কী মিটিং আছে?',
                        'আগামীকাল সকাল ১০টায় ডাক্তারের অ্যাপয়েন্টমেন্ট যোগ করো।',
                        'Android ফোনে APK বানানোর ধাপগুলো সংক্ষেপে বলো।',
                      ].map((prompt) => (
                        <button
                          key={prompt}
                          type="button"
                          onClick={() => void sendMessage(prompt)}
                          className="text-left p-3.5 rounded-xl border border-[#25302B] bg-[#0F1412] hover:border-emerald-500/50 text-sm text-[#DCE5E0] transition-colors"
                        >
                          {prompt}
                        </button>
                      ))}
                    </div>
                  </div>
                ) : (
                  messages.map((msg) => (
                    <div
                      key={msg.id}
                      className={`flex ${msg.isUser ? 'justify-end' : 'justify-start'}`}
                    >
                      <div
                        className={`max-w-[85%] rounded-2xl px-4 py-3 text-sm leading-relaxed space-y-2 ${
                          msg.isUser
                            ? 'bg-[#19201D] border border-emerald-500/35 text-[#E6ECE9]'
                            : 'bg-[#0D1110] border border-[#25302B] text-[#DCE5E0]'
                        }`}
                      >
                        <div className="text-[11px] font-medium text-[#96A59D]">
                          {msg.isUser ? 'আপনি' : 'NIRA'}
                        </div>
                        <div className="whitespace-pre-wrap">{msg.text}</div>
                        {msg.sources && msg.sources.length > 0 && (
                          <div className="pt-2 border-t border-[#202925] space-y-1">
                            <div className="text-xs text-[#96A59D]">সূত্রসমূহ</div>
                            {msg.sources.map((src) => (
                              <a
                                key={src.url}
                                href={src.url}
                                target="_blank"
                                rel="noreferrer"
                                className="flex items-center gap-1.5 text-xs text-emerald-400 hover:underline truncate"
                              >
                                <ExternalLink className="w-3 h-3 shrink-0" />
                                <span className="truncate">{src.title}</span>
                              </a>
                            ))}
                          </div>
                        )}
                      </div>
                    </div>
                  ))
                )}
                <div ref={chatEndRef} />
              </div>

              <form
                onSubmit={(e) => {
                  e.preventDefault();
                  void sendMessage();
                }}
                className="p-4 border-t border-[#25302B] flex items-center gap-2.5"
              >
                {status === 'শুনছি...' || status === 'বলছি...' ? (
                  <button
                    type="button"
                    onClick={stopSpeakingOrListening}
                    className="min-h-[44px] min-w-[44px] rounded-xl bg-amber-500 text-[#0A0D0C] flex items-center justify-center hover:bg-amber-400 transition-colors shrink-0"
                    aria-label="থামুন"
                  >
                    <Square className="w-4 h-4" />
                  </button>
                ) : (
                  <button
                    type="button"
                    onClick={startVoiceInput}
                    className="min-h-[44px] min-w-[44px] rounded-xl bg-emerald-500 text-[#0A0D0C] flex items-center justify-center hover:bg-emerald-400 transition-colors shrink-0"
                    aria-label="ভয়েসে কথা বলুন"
                  >
                    <Mic className="w-4 h-4" />
                  </button>
                )}

                <input
                  type="text"
                  value={inputText}
                  onChange={(e) => setInputText(e.target.value)}
                  placeholder="নীরাকে কিছু বলুন বা লিখুন..."
                  className="flex-1 min-h-[44px] rounded-xl bg-[#0A0D0C] border border-[#25302B] px-4 text-sm text-[#E6ECE9] placeholder-[#6B7972] focus:outline-none focus:border-emerald-500"
                />

                <button
                  type="submit"
                  disabled={!inputText.trim() || status === 'ভাবছি...'}
                  className="min-h-[44px] px-4 rounded-xl bg-[#19201D] border border-[#25302B] text-emerald-400 hover:border-emerald-500/50 disabled:opacity-50 inline-flex items-center gap-2 text-sm font-medium whitespace-nowrap shrink-0"
                >
                  <Send className="w-4 h-4" />
                  <span className="hidden sm:inline">পাঠান</span>
                </button>
              </form>
            </section>

            {/* Right Column: Google Calendar + Android Build Quick Card */}
            <aside className="lg:col-span-4 space-y-6">
              <div className="rounded-2xl bg-[#121715] border border-[#25302B] p-5 space-y-4">
                <div className="flex items-center justify-between gap-2">
                  <div className="flex items-center gap-2 text-sm font-semibold text-[#E6ECE9]">
                    <Calendar className="w-4 h-4 text-emerald-400" />
                    <span>Google Calendar</span>
                  </div>
                  {!needsAuth && (
                    <button
                      type="button"
                      onClick={() => void handleLogout()}
                      className="text-xs text-[#96A59D] hover:text-[#E6ECE9] inline-flex items-center gap-1"
                    >
                      <LogOut className="w-3.5 h-3.5" />
                      <span>সাইন আউট</span>
                    </button>
                  )}
                </div>

                {needsAuth ? (
                  <div className="space-y-3">
                    <p className="text-xs text-[#96A59D] leading-relaxed">
                      আপনার অনুমতি সাপেক্ষে আসন্ন ইভেন্ট দেখতে ও নতুন ইভেন্ট যোগ করতে Google Calendar সংযুক্ত করুন।
                    </p>
                    <GoogleSignInButton onClick={handleGoogleLogin} loading={isLoggingIn} />
                  </div>
                ) : (
                  <div className="space-y-3">
                    <div className="text-xs text-[#96A59D]">
                      অ্যাকাউন্ট: <span className="text-[#E6ECE9]">{user?.email || user?.displayName}</span>
                    </div>
                    {loadingCalendar ? (
                      <div className="text-xs text-[#96A59D]">ইভেন্ট লোড হচ্ছে...</div>
                    ) : calendarEvents.length === 0 ? (
                      <div className="text-xs text-[#96A59D]">সামনে কোনো নির্ধারিত ইভেন্ট নেই।</div>
                    ) : (
                      <div className="space-y-2 max-h-60 overflow-y-auto">
                        {calendarEvents.slice(0, 6).map((ev) => (
                          <div
                            key={ev.id}
                            className="p-2.5 rounded-xl bg-[#0D1110] border border-[#202925] flex items-start justify-between gap-2"
                          >
                            <div className="min-w-0">
                              <div className="text-xs font-medium text-[#E6ECE9] truncate">
                                {ev.summary}
                              </div>
                              <div className="text-[11px] text-[#96A59D] font-mono tabular-nums">
                                {new Date(ev.start).toLocaleString('bn-BD', {
                                  dateStyle: 'medium',
                                  timeStyle: ev.start.includes('T') ? 'short' : undefined,
                                })}
                              </div>
                            </div>
                            <button
                              type="button"
                              onClick={() =>
                                setPendingCalendar({
                                  type: 'DELETE',
                                  eventId: ev.id,
                                  summary: ev.summary,
                                })
                              }
                              className="p-1 text-[#7A8981] hover:text-red-400 shrink-0"
                              aria-label="ইভেন্ট মুছুন"
                            >
                              <Trash2 className="w-3.5 h-3.5" />
                            </button>
                          </div>
                        ))}
                      </div>
                    )}
                    <button
                      type="button"
                      onClick={() => setActiveTab('calendar')}
                      className="text-xs text-emerald-400 hover:underline"
                    >
                      সব ইভেন্ট ও নতুন ইভেন্ট যোগ করুন →
                    </button>
                  </div>
                )}
              </div>

              <div className="rounded-2xl bg-[#121715] border border-[#25302B] p-5 space-y-3">
                <h2 className="text-sm font-semibold text-[#E6ECE9]">
                  নেটিভ Android APK প্রজেক্ট প্রস্তুত
                </h2>
                <p className="text-xs text-[#96A59D] leading-relaxed">
                  Kotlin + Jetpack Compose + Room + Keystore + GitHub Actions Workflow সহ সম্পূর্ণ সোর্স কোড তৈরি রয়েছে। ফোনে ZIP নামিয়ে GitHub-এ দিলেই APK বিল্ড হবে।
                </p>
                <div className="flex flex-wrap items-center gap-3 pt-1">
                  <a
                    href="/api/android/download-zip"
                    className="px-3.5 py-2 rounded-lg bg-emerald-500 text-[#0A0D0C] text-xs font-semibold hover:bg-emerald-400 transition-colors whitespace-nowrap shrink-0"
                  >
                    Download Android ZIP
                  </a>
                  <button
                    type="button"
                    onClick={() => setActiveTab('android')}
                    className="text-xs text-[#C6D1CB] hover:text-emerald-400 underline"
                  >
                    সোর্স কোড ও গাইড দেখুন
                  </button>
                </div>
              </div>
            </aside>
          </div>
        )}

        {activeTab === 'calendar' && (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
            <div className="lg:col-span-7 rounded-2xl bg-[#121715] border border-[#25302B] p-6 space-y-4">
              <div className="flex items-center justify-between gap-4">
                <div>
                  <h2 className="text-xl font-semibold text-[#E6ECE9]">Google Calendar ইভেন্টসমূহ</h2>
                  <p className="text-xs text-[#96A59D]">
                    {needsAuth ? 'সংযুক্ত করতে সাইন ইন করুন' : `সংযুক্ত অ্যাকাউন্ট: ${user?.email || ''}`}
                  </p>
                </div>
                {!needsAuth && (
                  <button
                    type="button"
                    onClick={() => void refreshCalendar()}
                    className="px-3 py-1.5 rounded-lg border border-[#25302B] text-xs text-[#E6ECE9] hover:bg-[#19201D]"
                  >
                    রিফ্রেশ
                  </button>
                )}
              </div>

              {needsAuth ? (
                <div className="py-8 space-y-4">
                  <p className="text-sm text-[#96A59D]">
                    আপনার ক্যালেন্ডার দেখতে ও পরিচালনা করতে নিচের বাটনে ট্যাপ করে অনুমতি দিন।
                  </p>
                  <GoogleSignInButton onClick={handleGoogleLogin} loading={isLoggingIn} />
                </div>
              ) : loadingCalendar ? (
                <div className="py-8 text-sm text-[#96A59D]">ক্যালেন্ডার ইভেন্ট লোড হচ্ছে...</div>
              ) : calendarEvents.length === 0 ? (
                <div className="py-8 text-sm text-[#96A59D]">কোনো আসন্ন ইভেন্ট পাওয়া যায়নি।</div>
              ) : (
                <div className="divide-y divide-[#202925]">
                  {calendarEvents.map((ev) => (
                    <div key={ev.id} className="py-3.5 flex items-center justify-between gap-4">
                      <div>
                        <div className="text-sm font-medium text-[#E6ECE9]">{ev.summary}</div>
                        <div className="text-xs text-[#96A59D] font-mono tabular-nums">
                          {ev.start}
                        </div>
                      </div>
                      <button
                        type="button"
                        onClick={() =>
                          setPendingCalendar({
                            type: 'DELETE',
                            eventId: ev.id,
                            summary: ev.summary,
                          })
                        }
                        className="px-3 py-1.5 rounded-lg border border-[#25302B] text-xs text-red-400 hover:bg-red-500/10 whitespace-nowrap shrink-0"
                      >
                        মুছুন
                      </button>
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="lg:col-span-5 rounded-2xl bg-[#121715] border border-[#25302B] p-6 space-y-4 h-fit">
              <h3 className="text-lg font-semibold text-[#E6ECE9]">নতুন ইভেন্ট যোগ করুন</h3>
              <p className="text-xs text-[#96A59D]">
                যেকোনো ইভেন্ট তৈরি বা মুছে ফেলার আগে আপনার চূড়ান্ত নিশ্চিতকরণ নেওয়া হবে।
              </p>
              <div className="space-y-3">
                <input
                  type="text"
                  value={newEventTitle}
                  onChange={(e) => setNewEventTitle(e.target.value)}
                  placeholder="ইভেন্টের নাম (যেমন: টিম মিটিং)"
                  className="w-full min-h-[42px] rounded-xl bg-[#0A0D0C] border border-[#25302B] px-3.5 text-sm text-[#E6ECE9]"
                />
                <input
                  type="date"
                  value={newEventDate}
                  onChange={(e) => setNewEventDate(e.target.value)}
                  className="w-full min-h-[42px] rounded-xl bg-[#0A0D0C] border border-[#25302B] px-3.5 text-sm text-[#E6ECE9]"
                />
                <div className="grid grid-cols-2 gap-3">
                  <input
                    type="time"
                    value={newEventStartTime}
                    onChange={(e) => setNewEventStartTime(e.target.value)}
                    className="min-h-[42px] rounded-xl bg-[#0A0D0C] border border-[#25302B] px-3 text-sm text-[#E6ECE9]"
                  />
                  <input
                    type="time"
                    value={newEventEndTime}
                    onChange={(e) => setNewEventEndTime(e.target.value)}
                    className="min-h-[42px] rounded-xl bg-[#0A0D0C] border border-[#25302B] px-3 text-sm text-[#E6ECE9]"
                  />
                </div>
                <button
                  type="button"
                  disabled={needsAuth || !newEventTitle.trim() || !newEventDate}
                  onClick={proposeManualEventCreate}
                  className="w-full min-h-[44px] rounded-xl bg-emerald-500 text-[#0A0D0C] font-medium text-sm hover:bg-emerald-400 disabled:opacity-50 inline-flex items-center justify-center gap-2"
                >
                  <Plus className="w-4 h-4" />
                  <span>ইভেন্ট যোগ করার প্রস্তাব দিন</span>
                </button>
              </div>
            </div>
          </div>
        )}

        {activeTab === 'memory' && (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
            <div className="lg:col-span-5 rounded-2xl bg-[#121715] border border-[#25302B] p-6 space-y-4 h-fit">
              <h2 className="text-lg font-semibold text-[#E6ECE9]">স্থানীয় মেমোরি যোগ করুন</h2>
              <p className="text-xs text-[#96A59D]">
                এই তথ্য কেবল আপনার ডিভাইসে সংরক্ষিত থাকে। NIRA কেবল প্রাসঙ্গিক মেমোরি ব্যবহার করে উত্তর সাজায়।
              </p>
              <div className="flex gap-2">
                {(
                  [
                    ['FACT', 'ব্যক্তিগত তথ্য'],
                    ['PREFERENCE', 'পছন্দ'],
                    ['PROJECT', 'চলমান কাজ'],
                  ] as const
                ).map(([cat, label]) => (
                  <button
                    key={cat}
                    type="button"
                    onClick={() => setMemCategory(cat)}
                    className={`px-3 py-1.5 rounded-lg text-xs font-medium border transition-colors ${
                      memCategory === cat
                        ? 'bg-emerald-500/15 border-emerald-500 text-emerald-300'
                        : 'border-[#25302B] text-[#96A59D]'
                    }`}
                  >
                    {label}
                  </button>
                ))}
              </div>
              <textarea
                rows={3}
                value={memContent}
                onChange={(e) => setMemContent(e.target.value)}
                placeholder="যেমন: আমি Redmi Note Android 12 ব্যবহার করি এবং বাংলায় উত্তর পছন্দ করি।"
                className="w-full rounded-xl bg-[#0A0D0C] border border-[#25302B] p-3 text-sm text-[#E6ECE9]"
              />
              <input
                type="text"
                value={memKeywords}
                onChange={(e) => setMemKeywords(e.target.value)}
                placeholder="কীওয়ার্ড (যেমন: phone, bangla)"
                className="w-full min-h-[42px] rounded-xl bg-[#0A0D0C] border border-[#25302B] px-3.5 text-sm text-[#E6ECE9]"
              />
              <button
                type="button"
                onClick={addLocalMemory}
                disabled={!memContent.trim()}
                className="w-full min-h-[44px] rounded-xl bg-emerald-500 text-[#0A0D0C] font-medium text-sm hover:bg-emerald-400 disabled:opacity-50"
              >
                স্থানীয় মেমোরিতে সংরক্ষণ করুন
              </button>
            </div>

            <div className="lg:col-span-7 rounded-2xl bg-[#121715] border border-[#25302B] p-6 space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <h2 className="text-lg font-semibold text-[#E6ECE9]">
                  সংরক্ষিত মেমোরি ({filteredMemories.length})
                </h2>
                {memories.length > 0 && (
                  <button
                    type="button"
                    onClick={() => setConfirmClearAll(true)}
                    className="text-xs text-red-400 hover:underline"
                  >
                    সব মেমোরি ও চ্যাট মুছুন
                  </button>
                )}
              </div>

              <input
                type="text"
                value={memSearch}
                onChange={(e) => setMemSearch(e.target.value)}
                placeholder="মেমোরি খুঁজুন..."
                className="w-full min-h-[42px] rounded-xl bg-[#0A0D0C] border border-[#25302B] px-3.5 text-sm text-[#E6ECE9]"
              />

              {filteredMemories.length === 0 ? (
                <div className="py-8 text-sm text-[#96A59D]">
                  কোনো মেমোরি সংরক্ষিত নেই। বাম পাশ থেকে যোগ করুন।
                </div>
              ) : (
                <div className="divide-y divide-[#202925]">
                  {filteredMemories.map((m) => (
                    <div key={m.id} className="py-3 flex items-start justify-between gap-4">
                      <div className="space-y-1">
                        <div className="text-xs text-emerald-400">
                          {m.category}
                          {m.keywords ? ` · ${m.keywords}` : ''}
                        </div>
                        <div className="text-sm text-[#E6ECE9]">{m.content}</div>
                      </div>
                      <button
                        type="button"
                        onClick={() =>
                          setMemories((prev) => prev.filter((item) => item.id !== m.id))
                        }
                        className="p-1.5 text-[#7A8981] hover:text-red-400 shrink-0"
                        aria-label="মুছুন"
                      >
                        <Trash2 className="w-4 h-4" />
                      </button>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        )}

        {activeTab === 'android' && <AndroidBuildHub />}
      </main>

      {/* Mandatory Confirmation Modal for Calendar Create / Delete */}
      <ConfirmModal
        open={Boolean(pendingCalendar)}
        title={
          pendingCalendar?.type === 'DELETE'
            ? 'Google Calendar ইভেন্ট মুছে ফেলবেন?'
            : 'Google Calendar-এ ইভেন্ট যোগ করবেন?'
        }
        description={
          pendingCalendar?.type === 'DELETE'
            ? `"${pendingCalendar.summary}" ইভেন্টটি আপনার Google Calendar থেকে স্থায়ীভাবে মুছে যাবে।`
            : `শিরোনাম: ${pendingCalendar?.summary || ''}\nশুরু: ${pendingCalendar?.startIso || ''}\nশেষ: ${pendingCalendar?.endIso || ''}`
        }
        confirmLabel={
          pendingCalendar?.type === 'DELETE' ? 'হ্যাঁ, মুছে ফেলুন' : 'হ্যাঁ, যোগ করুন'
        }
        destructive={pendingCalendar?.type === 'DELETE'}
        busy={calendarActionBusy}
        onConfirm={() => void executeConfirmedCalendarAction()}
        onCancel={() => setPendingCalendar(null)}
      />

      {/* Confirmation Modal for Clearing Local Memory & Chat */}
      <ConfirmModal
        open={confirmClearAll}
        title="সব স্থানীয় মেমোরি ও ইতিহাস মুছে ফেলবেন?"
        description="এই ডিভাইসে সংরক্ষিত সব মেমোরি এবং কথোপকথনের ইতিহাস মুছে যাবে।"
        confirmLabel="সব মুছে ফেলুন"
        destructive
        onConfirm={() => {
          setMemories([]);
          setMessages([]);
          setConfirmClearAll(false);
        }}
        onCancel={() => setConfirmClearAll(false)}
      />
    </div>
  );
}
