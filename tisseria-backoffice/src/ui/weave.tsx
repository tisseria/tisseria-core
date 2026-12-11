"use client";

export function HeroWave({ className = '' }: { className?: string }) {
  return (
    <svg className={className} viewBox="0 0 720 180" preserveAspectRatio="xMaxYMid slice" aria-hidden="true">
      <path d="M40 130 C 140 40, 230 150, 340 78 S 540 18, 720 92" fill="none" stroke="var(--thread-0)" strokeWidth="1.35" opacity=".45" />
      <path d="M20 148 C 130 58, 240 168, 350 96 S 560 36, 720 112" fill="none" stroke="var(--thread-2)" strokeWidth="1.15" opacity=".4" />
      <path d="M0 160 C 150 70, 250 176, 370 108 S 580 48, 720 128" fill="none" stroke="var(--thread-1)" strokeWidth="1.5" opacity=".6" />
      <path d="M80 118 C 180 38, 270 142, 390 72 S 590 12, 720 78" fill="none" stroke="var(--thread-0)" strokeWidth=".9" opacity=".28" />
    </svg>
  );
}
