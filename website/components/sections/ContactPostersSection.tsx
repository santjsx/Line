"use client";

import Image from "next/image";
import { useState } from "react";
import { LINE_RELEASE } from "@/lib/release";

interface PosterView {
  id: string;
  label: string;
  title: string;
  description: string;
  src: string;
  alt: string;
}

const POSTER_VIEWS: PosterView[] = [
  {
    id: "incoming",
    label: "Incoming",
    title: "Full-bleed arrival without pocket slips",
    description:
      "A contact's custom poster fills the lock screen behind Line's clean incoming call controls so arrivals look intentional without accidental taps.",
    src: `/assets/screenshots/poster-incoming.webp?v=${LINE_RELEASE.version}`,
    alt: "Line incoming call screen showing Aarav Sharma contact poster on Jio 5G",
  },
  {
    id: "calling",
    label: "Active call",
    title: "Controls tuned to every palette",
    description:
      "Action chips and typography adapt contrast automatically against bright photos or twilight gradients so speaker, mute, and end-call stay clear.",
    src: `/assets/screenshots/poster-calling.webp?v=${LINE_RELEASE.version}`,
    alt: "Line active call screen for Aarav Sharma with adaptive call controls over contact poster",
  },
  {
    id: "monogram",
    label: "Default",
    title: "Calm fallback when no poster is set",
    description:
      "Contacts without a custom poster fall back cleanly to a compact monogram avatar on a dark plum canvas.",
    src: `/assets/screenshots/incoming.webp?v=${LINE_RELEASE.version}`,
    alt: "Line incoming call screen for Ananya Iyer showing monogram avatar on dark plum canvas",
  },
];

export function ContactPostersSection() {
  const [selectedId, setSelectedId] = useState<string>("incoming");
  const activeIndex = Math.max(
    0,
    POSTER_VIEWS.findIndex((v) => v.id === selectedId),
  );
  const current = POSTER_VIEWS[activeIndex] ?? POSTER_VIEWS[0];
  const count = POSTER_VIEWS.length;
  const clipLeft = (activeIndex / count) * 100;
  const clipRight = ((count - 1 - activeIndex) / count) * 100;

  return (
    <section
      id="posters"
      aria-labelledby="posters-heading"
      className="border-b border-white/[0.08] bg-[#18121E] py-20 sm:py-28"
    >
      <div className="mx-auto grid max-w-6xl items-center gap-12 px-5 sm:px-8 lg:grid-cols-[1.05fr_0.95fr] lg:gap-16">
        <div>
          <h2
            id="posters-heading"
            className="font-editorial text-balance text-[clamp(2.2rem,4vw,3.4rem)] font-normal leading-[1.04] tracking-[-0.03em] text-[#F7EFF6]"
          >
            Every caller arrives with character.
          </h2>
          <p className="mt-5 max-w-[44ch] text-pretty text-base text-[#B8A5B8]">
            Create a full-screen poster with a photo or gradient. Give the contact a separate avatar with custom colors, a gallery photo, or initials over a photo.
          </p>

          {/* GPU-composited clip-path segmented control for instant, interruptible color transition */}
          <div className="relative mt-8 inline-grid w-full max-w-[360px] grid-cols-3 rounded-full bg-[#141019] p-1 ring-1 ring-white/10">
            <div role="tablist" aria-label="Contact poster states" className="contents">
              {POSTER_VIEWS.map((view) => {
                const active = view.id === current.id;
                return (
                  <button
                    key={view.id}
                    type="button"
                    role="tab"
                    aria-selected={active}
                    onClick={() => setSelectedId(view.id)}
                    className="link-quiet relative z-10 min-h-10 cursor-pointer rounded-full px-3 text-sm font-medium text-[#B8A5B8] hover:text-[#F7EFF6]"
                  >
                    {view.label}
                  </button>
                );
              })}
            </div>

            <div
              aria-hidden="true"
              className="pointer-events-none absolute inset-1 z-20 grid grid-cols-3 rounded-full bg-[#FFD29C]"
              style={{
                clipPath: `inset(0 ${clipRight}% 0 ${clipLeft}% round 9999px)`,
                transition: "clip-path 240ms cubic-bezier(0.23, 1, 0.32, 1)",
              }}
            >
              {POSTER_VIEWS.map((view) => (
                <span
                  key={view.id}
                  className="inline-flex min-h-10 items-center justify-center px-3 text-sm font-semibold text-[#141019]"
                >
                  {view.label}
                </span>
              ))}
            </div>
          </div>

          <div className="mt-7 max-w-[44ch] border-t border-white/[0.09] pt-5">
            <h3 className="text-base font-semibold text-[#F7EFF6]">
              {current.title}
            </h3>
            <p className="mt-1.5 text-sm leading-relaxed text-[#B8A5B8]">
              {current.description}
            </p>
          </div>
        </div>

        <div className="flex justify-center lg:justify-end">
          <div className="device-frame relative w-[248px] overflow-hidden sm:w-[276px]">
            <div className="relative aspect-[9/20] w-full">
              {POSTER_VIEWS.map((view) => {
                const active = view.id === current.id;
                return (
                  <Image
                    key={view.id}
                    src={view.src}
                    alt={view.alt}
                    fill
                    sizes="(max-width: 640px) 256px, 288px"
                    aria-hidden={!active}
                    className={`object-cover ${
                      active ? "opacity-100 scale-100" : "pointer-events-none opacity-0 scale-[1.015]"
                    }`}
                    style={{
                      transition:
                        "opacity 260ms cubic-bezier(0.23, 1, 0.32, 1), transform 320ms cubic-bezier(0.23, 1, 0.32, 1)",
                    }}
                  />
                );
              })}
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
