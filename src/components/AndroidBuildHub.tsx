import { useEffect, useState } from 'react';
import { Download, FileCode2, FolderGit2, Smartphone } from 'lucide-react';

interface AndroidFileEntry {
  path: string;
  size: number;
}

export function AndroidBuildHub() {
  const [files, setFiles] = useState<AndroidFileEntry[]>([]);
  const [selectedPath, setSelectedPath] = useState<string>(
    '.github/workflows/android-apk.yml'
  );
  const [fileContent, setFileContent] = useState<string>('');
  const [loadingList, setLoadingList] = useState(true);
  const [loadingFile, setLoadingFile] = useState(false);

  useEffect(() => {
    fetch('/api/android/files')
      .then((res) => res.json())
      .then((data: { files?: AndroidFileEntry[] }) => {
        const list = data.files || [];
        setFiles(list);
        if (list.length > 0 && !list.some((f) => f.path === selectedPath)) {
          setSelectedPath(list[0].path);
        }
      })
      .finally(() => setLoadingList(false));
  }, []);

  useEffect(() => {
    if (!selectedPath) return;
    setLoadingFile(true);
    fetch(`/api/android/file?path=${encodeURIComponent(selectedPath)}`)
      .then((res) => res.json())
      .then((data: { content?: string }) => {
        setFileContent(data.content || '');
      })
      .finally(() => setLoadingFile(false));
  }, [selectedPath]);

  return (
    <div className="space-y-8">
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6 items-stretch">
        <div className="lg:col-span-2 rounded-2xl bg-[#121715] border border-[#25302B] p-6 flex flex-col justify-between gap-5">
          <div className="space-y-3">
            <div className="text-xs text-emerald-400 font-medium">
              Kotlin · Jetpack Compose · Material 3 · Room SQLite · GitHub Actions
            </div>
            <h2 className="text-2xl font-semibold text-[#E6ECE9] text-balance">
              ফোন থেকেই GitHub-এ আপলোড করে অটো APK তৈরি করুন
            </h2>
            <p className="text-sm text-[#96A59D] leading-relaxed">
              কম্পিউটার ছাড়াই আপনার Redmi Note বা যেকোনো অ্যান্ড্রয়েড ফোন থেকে পুরো নেটিভ
              প্রজেক্ট ZIP আকারে ডাউনলোড করে GitHub-এর{' '}
              <span className="font-mono text-[#E6ECE9]">main</span> ব্রাঞ্চে আপলোড করলেই{' '}
              <span className="font-mono text-[#E6ECE9]">
                app/build/outputs/apk/debug/app-debug.apk
              </span>{' '}
              তৈরি হয়ে যাবে।
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-4">
            <a
              href="/api/android/download-zip"
              className="inline-flex items-center gap-2 px-5 py-2.5 rounded-lg bg-emerald-500 text-[#0A0D0C] font-medium text-sm hover:bg-emerald-400 transition-colors whitespace-nowrap shrink-0"
            >
              <Download className="w-4 h-4" />
              <span>Download Android ZIP</span>
            </a>
            <span className="text-xs text-[#96A59D] font-mono tabular-nums">
              {files.length} টি নেটিভ ফাইল প্রস্তুত
            </span>
          </div>
        </div>

        <div className="rounded-2xl bg-[#121715] border border-[#25302B] p-6 space-y-4">
          <div className="flex items-center gap-2 text-sm font-semibold text-[#E6ECE9]">
            <Smartphone className="w-4 h-4 text-emerald-400" />
            <span>ফোনে ব্যবহারের ৪ ধাপ</span>
          </div>
          <ol className="space-y-2.5 text-sm text-[#96A59D] list-decimal list-inside">
            <li>ওপরের বাটন থেকে <span className="text-[#E6ECE9]">nira-android-project.zip</span> নামিয়ে Extract করুন।</li>
            <li>ফোনের ব্রাউজারে GitHub-এ নতুন repo বানিয়ে ফাইলগুলো <span className="font-mono text-[#E6ECE9]">main</span> ব্রাঞ্চে আপলোড করুন।</li>
            <li>GitHub-এর <span className="text-[#E6ECE9]">Actions</span> ট্যাবে Build সফল হলে <span className="text-[#E6ECE9]">NIRA-debug-apk</span> Artifact নামান।</li>
            <li>Extract করে <span className="font-mono text-[#E6ECE9]">app-debug.apk</span> ফোনে ইনস্টল করুন এবং Settings-এ API Key দিন।</li>
          </ol>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-stretch">
        <div className="lg:col-span-4 rounded-2xl bg-[#121715] border border-[#25302B] overflow-hidden flex flex-col">
          <div className="px-4 py-3 border-b border-[#25302B] flex items-center justify-between">
            <div className="flex items-center gap-2 text-sm font-medium text-[#E6ECE9]">
              <FolderGit2 className="w-4 h-4 text-emerald-400" />
              <span>অ্যান্ড্রয়েড প্রজেক্ট ফাইলসমূহ</span>
            </div>
            <span className="text-xs text-[#96A59D] font-mono tabular-nums">
              {files.length}
            </span>
          </div>
          <div className="max-h-[460px] overflow-y-auto divide-y divide-[#1D2622]">
            {loadingList ? (
              <div className="p-4 text-sm text-[#96A59D]">ফাইল তালিকা লোড হচ্ছে...</div>
            ) : (
              files.map((entry) => {
                const active = entry.path === selectedPath;
                return (
                  <button
                    key={entry.path}
                    type="button"
                    onClick={() => setSelectedPath(entry.path)}
                    className={`w-full text-left px-4 py-2.5 flex items-center justify-between gap-3 text-xs transition-colors ${
                      active
                        ? 'bg-[#19201D] text-emerald-400 font-medium'
                        : 'text-[#C6D1CB] hover:bg-[#161C19]'
                    }`}
                  >
                    <span className="truncate font-mono">{entry.path}</span>
                    <span className="text-[#7A8981] font-mono tabular-nums shrink-0">
                      {Math.max(1, Math.round(entry.size / 1024))} KB
                    </span>
                  </button>
                );
              })
            )}
          </div>
        </div>

        <div className="lg:col-span-8 rounded-2xl bg-[#121715] border border-[#25302B] overflow-hidden flex flex-col">
          <div className="px-4 py-3 border-b border-[#25302B] flex items-center justify-between gap-4">
            <div className="flex items-center gap-2 text-xs font-mono text-[#E6ECE9] truncate">
              <FileCode2 className="w-4 h-4 text-emerald-400 shrink-0" />
              <span className="truncate">{selectedPath}</span>
            </div>
          </div>
          <pre className="p-4 text-xs leading-relaxed font-mono text-[#D2DDD7] overflow-auto max-h-[460px] flex-1 bg-[#0D1110]">
            {loadingFile ? 'ফাইল পড়া হচ্ছে...' : fileContent}
          </pre>
        </div>
      </div>
    </div>
  );
}
