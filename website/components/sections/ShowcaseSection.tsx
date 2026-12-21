"use client";

import Image from "next/image";
import { useEffect, useRef, useState } from "react";
import { CloseIcon } from "@/components/icons/LineSignatureIcons";
import { LINE_RELEASE } from "@/lib/release";

interface ShowcaseItem {
  id: string;
  title: string;
  subtitle: string;
  src: string;
  alt: string;
  width: number;
  height: number;
}

const ITEMS: ShowcaseItem[] = [
  {
    id: "recent",
    title: "Grouped call history",
    subtitle:
      "Consecutive calls fold cleanly by day and caller with subtle directional marks.",
    src: `/assets/screenshots/recent.webp?v=${LINE_RELEASE.version}`,
    alt: "Line Recents screen with grouped call history and floating navigation",
    width: 540,
    height: 1200,
  },
  {
    id: "dialpad",
    title: "Fixed-geometry T9 keypad",
    subtitle:
      "Match names or numbers without shifting, with inline SIM switching.",
    src: `/assets/screenshots/dialpad-t9.webp?v=${LINE_RELEASE.version}`,
    alt: "Line dialpad keypad showing live Priya Deshmukh T9 contact match above the 12-key grid",
    width: 540,
    height: 1200,
  },
  {
    id: "contacts",
    title: "Favorites and quick index",
    subtitle:
      "Keep frequent people pinned above and scrub directly down your A to Z contact list.",
    src: `/assets/screenshots/contacts.webp?v=${LINE_RELEASE.version}`,
    alt: "Line Contacts view showing Favorites cards and alphabetical scrubber",
    width: 540,
    height: 1200,
  },
];

export function ShowcaseSection() {
  const [active, setActive] = useState<ShowcaseItem | null>(null);
  const dialogRef = useRef<HTMLDialogElement | null>(null);
  const lastTriggerRef = useRef<HTMLButtonElement | null>(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;

    if (active && !dialog.open) {
      dialog.showModal();
    } else if (!active && dialog.open) {
      dialog.close();
    }
  }, [active]);

  const closeModal = () => {
    setActive(null);
    window.requestAnimationFrame(() => lastTriggerRef.current?.focus());
  };

  return (
    <section
      id="showcase"
      aria-labelledby="showcase-heading"
      className="border-b border-white/[0.08] bg-[#141019] py-20 sm:py-28"
    >
      <div className="mx-auto max-w-6xl px-5 sm:px-8">
        <div className="grid gap-4 md:grid-cols-2 md:items-end md:gap-12">
          <h2
            id="showcase-heading"
            className="text-balance text-[clamp(1.875rem,3.2vw,2.75rem)] font-semibold leading-[1.08] tracking-[-0.03em] text-[#F7EFF6]"
          >
            Built around real calls.
          </h2>
          <p className="max-w-[44ch] text-pretty text-base text-[#B8A5B8]">
            Everyday screens stay calm and legible, saving expressive artwork and type for live conversations.
          </p>
        </div>

        <div className="mt-14 grid gap-10 md:grid-cols-3 md:gap-8">
          {ITEMS.map((item) => (
            <figure
              key={item.id}
              className="mx-auto flex w-full max-w-[280px] flex-col md:mx-0 md:max-w-none"
            >
              <button
                type="button"
                onClick={(e) => {
                  lastTriggerRef.current = e.currentTarget;
                  setActive(item);
                }}
                aria-label={`Inspect ${item.title} screenshot`}
                className="showcase-frame device-frame block w-full cursor-zoom-in overflow-hidden text-left"
              >
                <Image
                  src={item.src}
                  alt={item.alt}
                  width={item.width}
                  height={item.height}
                  className="showcase-img aspect-[9/20] h-auto w-full object-cover"
                />
              </button>

              <figcaption className="mt-5">
                <h3 className="text-base font-semibold tracking-[-0.01em] text-[#F7EFF6]">
                  {item.title}
                </h3>
                <p className="mt-1.5 max-w-[38ch] text-sm leading-relaxed text-[#B8A5B8]">
                  {item.subtitle}
                </p>
              </figcaption>
            </figure>
          ))}
        </div>
      </div>

      <dialog
        ref={dialogRef}
        onCancel={(e) => {
          e.preventDefault();
          closeModal();
        }}
        onClick={(e) => {
          if (e.target === dialogRef.current) closeModal();
        }}
        aria-labelledby="lightbox-heading"
        className="m-auto w-[min(92vw,420px)] rounded-[2rem] border border-white/12 bg-[#141019] p-4 text-[#F7EFF6] backdrop:bg-[#09070C]/85 backdrop:backdrop-blur-md"
      >
        {active && (
          <div>
            <div className="mb-3 flex items-center justify-between gap-3">
              <h3
                id="lightbox-heading"
                className="text-base font-semibold text-[#F7EFF6]"
              >
                {active.title}
              </h3>
              <button
                type="button"
                onClick={closeModal}
                aria-label="Close preview"
                className="btn-tactile-icon inline-flex h-10 w-10 items-center justify-center rounded-full border border-white/12 bg-[#1C1622] text-[#F7EFF6] hover:border-[#FFD29C]/40"
              >
                <CloseIcon className="h-4 w-4" />
              </button>
            </div>
            <Image
              src={active.src}
              alt={active.alt}
              width={active.width}
              height={active.height}
              className="aspect-[9/20] h-auto max-h-[76dvh] w-full rounded-[1.5rem] bg-[#1C1622] object-contain"
            />
          </div>
        )}
      </dialog>
    </section>
  );
}
