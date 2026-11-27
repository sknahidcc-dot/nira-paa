export type WebAgentStatus =
  | 'প্রস্তুত'
  | 'শুনছি...'
  | 'ভাবছি...'
  | 'ওয়েবে খুঁজছি...'
  | 'ক্যালেন্ডার দেখছি...'
  | 'বলছি...';

interface NiraOrbWebProps {
  status: WebAgentStatus;
}

export function NiraOrbWeb({ status }: NiraOrbWebProps) {
  const active = status !== 'প্রস্তুত';

  return (
    <div className="relative flex items-center justify-center w-20 h-20 select-none">
      <div
        className={`absolute inset-0 rounded-full transition-transform duration-300 ${
          active ? 'scale-110 bg-emerald-500/20 blur-md' : 'scale-100 bg-emerald-500/10 blur-sm'
        }`}
      />
      <div
        className={`absolute inset-1 rounded-full border border-emerald-400/40 ${
          active ? 'nira-orb-orbit' : ''
        }`}
      />
      <div
        className={`relative w-12 h-12 rounded-full bg-gradient-to-br from-emerald-300 via-emerald-500 to-emerald-950 shadow-lg shadow-emerald-950/60 ${
          active ? 'nira-orb-breathe' : ''
        }`}
      />
    </div>
  );
}
