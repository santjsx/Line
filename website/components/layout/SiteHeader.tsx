"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { LineBrandMark } from "@/components/icons/LineSignatureIcons";
import { LINE_RELEASE } from "@/lib/release";

export function SiteHeader({ isSubpage = false }: { isSubpage?: boolean }) {
  const [scrolled, setScrolled] = useState(isSubpage);
  const featuresHref = isSubpage ? "/#essentials" : "#essentials";
  const themesHref = isSubpage ? "/#themes" : "#themes";

  useEffect(() => {
    if (isSubpage) {
      setScrolled(true);
      return;
    }
    const onScroll = () => setScrolled(window.scrollY > 12);
    onScroll();
    window.addEventListener("scroll", onScroll, { passive: true });
    return () => window.removeEventListener("scroll", onScroll);
  }, [isSubpage]);

  return (
    <header
      className={`header-surface fixed inset-x-0 top-0 z-40 border-b ${
        scrolled
          ? "border-white/10 bg-[#141019]/82 backdrop-blur-md"
          : "border-transparent bg-transparent"
      }`}
    >
      <div className="mx-auto flex h-16 max-w-6xl items-center justify-between gap-4 px-5 sm:px-8">
        <Link
          href={isSubpage ? "/" : "#top"}
          className="link-quiet inline-flex min-h-11 items-center gap-2.5 text-[#F7EFF6]"
        >
          <LineBrandMark className="h-7 w-7 rounded-lg" />
          <span className="text-[1.0625rem] font-semibold tracking-[-0.02em]">
            Line
          </span>
        </Link>

        <nav
          aria-label="Primary navigation"
          className="flex items-center gap-5 sm:gap-7"
        >
          <Link
            href={themesHref}
            className="link-quiet inline-flex min-h-11 items-center text-sm font-medium text-[#B8A5B8] hover:text-[#F7EFF6]"
          >
            Themes
          </Link>
          <Link
            href={featuresHref}
            className="link-quiet hidden min-h-11 items-center text-sm font-medium text-[#B8A5B8] hover:text-[#F7EFF6] sm:inline-flex"
          >
            Features
          </Link>
          <a
            href={LINE_RELEASE.repoUrl}
            target="_blank"
            rel="noopener noreferrer"
            className="link-quiet hidden min-h-11 items-center text-sm font-medium text-[#B8A5B8] hover:text-[#F7EFF6] sm:inline-flex"
          >
            GitHub
          </a>
          <a
            href={LINE_RELEASE.apkDownloadUrl}
            className="btn-tactile inline-flex min-h-10 items-center rounded-full bg-[#F7EFF6] px-4 text-sm font-semibold text-[#141019] hover:bg-[#FFD29C]"
          >
            Download
          </a>
        </nav>
      </div>
    </header>
  );
}
