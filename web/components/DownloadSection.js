"use client";

import { useEffect, useState } from "react";

const REPO = "https://github.com/abukiw86-oss/pyMob";
const LATEST = `${REPO}/releases/latest/download`;

/**
 * The four ABI splits produced by assembleRelease (see readme.md).
 * Sizes are the measured R8 release sizes.
 */
const BUILDS = [
  {
    id: "arm64-v8a",
    file: "app-arm64-v8a-release.apk",
    arch: "arm64-v8a",
    bits: "64-bit ARM",
    size: "≈31 MB",
    icon: "📱",
    what: "Modern Android phones",
    detail:
      "The right choice for almost everyone: phones from 2017 onward (Snapdragon, Exynos, Dimensity, Tensor) run 64-bit ARM.",
    good: ["Most current phones", "64-bit ARM (ARMv8+)", "Recommended default"],
  },
  {
    id: "armeabi-v7a",
    file: "app-armeabi-v7a-release.apk",
    arch: "armeabi-v7a",
    bits: "32-bit ARM",
    size: "≈26 MB",
    icon: "📲",
    what: "Older / budget phones",
    detail:
      "For Android devices that only support 32-bit ARM (mostly pre-2017 hardware or very cheap models). Smallest download.",
    good: ["Older 32-bit phones", "Android 8.0+ (API 26)", "Smallest APK"],
  },
  {
    id: "x86_64",
    file: "app-x86_64-release.apk",
    arch: "x86_64",
    bits: "Intel / AMD 64-bit",
    size: "≈31 MB",
    icon: "🖥️",
    what: "Emulators & x86 tablets",
    detail:
      "Built for x86_64 devices: Android emulators on a PC, x86 Android tablets and Chromebooks. Rarely needed on real phones.",
    good: ["Android emulators", "x86 tablets / Chromebooks", "Intel / AMD 64-bit"],
  },
  {
    id: "universal",
    file: "app-universal-release.apk",
    arch: "universal",
    bits: "All architectures",
    size: "≈50 MB",
    icon: "🧰",
    what: "Works on any device",
    detail:
      "Every architecture bundled into one file. Largest download, but it always installs — the safe pick when detection fails.",
    good: ["Any supported device", "One file for everything", "Best fallback"],
  },
];

/**
 * Best-effort architecture detection.
 * 1. User-Agent / navigator.platform tokens (aarch64, armv7, x86_64 …).
 * 2. WebGL renderer string — Adreno/Mali/PowerVR mean ARM, Intel means x86.
 * Returns { apk, source } with apk matching a BUILDS id, or null.
 */
function detectArch() {
  if (typeof navigator === "undefined") return null;
  const hint = `${navigator.userAgent || ""} ${navigator.platform || ""}`.toLowerCase();

  if (/(aarch64|arm64|armv8)/.test(hint)) return { apk: "arm64-v8a", source: "ua" };
  if (/(armv7|armv6|armeabi)/.test(hint)) return { apk: "armeabi-v7a", source: "ua" };
  if (/(x86_64|amd64)/.test(hint)) return { apk: "x86_64", source: "ua" };
  if (/\bi[3-6]86\b|\bx86\b/.test(hint)) return { apk: "x86_64", source: "ua" };

  // No explicit token — read the GPU name from WebGL.
  try {
    const canvas = document.createElement("canvas");
    const gl =
      canvas.getContext("webgl") || canvas.getContext("experimental-webgl");
    if (gl) {
      const dbg = gl.getExtension("WEBGL_debug_renderer_info");
      const renderer = String(
        dbg ? gl.getParameter(dbg.UNMASKED_RENDERER_WEBGL) : gl.getParameter(gl.RENDERER),
      ).toLowerCase();
      if (/adreno|mali|powervr|imgtec|xclipse|immortalis|videocore/.test(renderer)) {
        return { apk: "arm64-v8a", source: "gpu" };
      }
      if (/intel|hd graphics|uhd|iris|adler/.test(renderer)) {
        return { apk: "x86_64", source: "gpu" };
      }
    }
  } catch {
    /* no WebGL — fall through */
  }
  return null;
}

function detectKind() {
  if (typeof navigator === "undefined") return "desktop";
  const ua = navigator.userAgent || "";
  const mobile = /Android/i.test(ua);
  const ios =
    /iPhone|iPad|iPod/i.test(ua) ||
    (/Macintosh/i.test(ua) && (navigator.maxTouchPoints || 0) > 1);
  if (mobile) return "android";
  if (ios) return "ios";
  const touch = (navigator.maxTouchPoints || 0) > 1;
  const small = window.matchMedia("(max-width: 820px)").matches;
  return touch && small ? "android" : "desktop";
}

export default function DownloadSection() {
  const [kind, setKind] = useState("desktop"); // android | ios | desktop
  const [detected, setDetected] = useState(null); // { apk, source } | null
  const [release, setRelease] = useState("loading"); // loading | ok | none

  useEffect(() => {
    setKind(detectKind());
    setDetected(detectArch());

    fetch("https://api.github.com/repos/abukiw86-oss/pyMob/releases/latest")
      .then((r) => {
        if (r.status === 404) setRelease("none");
        else if (r.ok) setRelease("ok");
        else setRelease("ok"); // rate-limited: links still point at latest
      })
      .catch(() => setRelease("ok"));
  }, []);

  // Only point at a build on actual Android devices — on a desktop the
  // detected arch is the host machine's, which nobody installs onto.
  const recommended =
    kind === "android" && detected
      ? BUILDS.find((b) => b.id === detected.apk)
      : null;
  const sourceNote =
    detected && detected.source === "gpu"
      ? "guessed from your GPU"
      : detected
        ? "read from your device"
        : null;

  return (
    <section id="download" className="section">
      <div className="wrap">
        <div className="section-head">
          <p className="section-kicker">// download</p>
          <h2 className="section-title">Get the APK for your phone</h2>
          <p className="section-sub">
            Signed release builds straight from GitHub Releases. This page reads
            your device architecture and points at the right one — if it cannot
            tell, every build is listed below with full details.
          </p>
        </div>

        {kind === "android" && recommended && (
          <div className="banner banner-reco">
            <div className="banner-icon">{recommended.icon}</div>
            <div className="banner-body">
              <p className="banner-title">
                Best match for your device:{" "}
                <strong>{recommended.arch}</strong> ({recommended.bits})
              </p>
              <p className="banner-text">
                {sourceNote ? `Detected ${sourceNote}. ` : ""}
                {recommended.detail}
              </p>
            </div>
            <a
              className="btn btn-amber"
              href={`${LATEST}/${recommended.file}`}
              download
            >
              Download {recommended.size}
            </a>
          </div>
        )}

        {kind === "android" && !recommended && (
          <div className="banner banner-note">
            <div className="banner-icon">🔎</div>
            <div className="banner-body">
              <p className="banner-title">Architecture not detected</p>
              <p className="banner-text">
                Your browser does not expose the CPU architecture. Grab the{" "}
                <strong>universal</strong> build — it always installs — or the{" "}
                <strong>arm64-v8a</strong> build if your phone is from 2017 or
                newer.
              </p>
            </div>
          </div>
        )}

        {kind === "ios" && (
          <div className="banner banner-note">
            <div className="banner-icon">🍎</div>
            <div className="banner-body">
              <p className="banner-title">PyMob is an Android app</p>
              <p className="banner-text">
                iPhones and iPads cannot install APK files. The builds below are
                for Android phones, tablets and emulators.
              </p>
            </div>
          </div>
        )}

        {kind === "desktop" && (
          <div className="banner banner-note">
            <div className="banner-icon">💻</div>
            <div className="banner-body">
              <p className="banner-title">Showing all four builds</p>
              <p className="banner-text">
                We could not detect a phone on this connection, so every
                architecture is listed below. Pick the one that matches the
                device you are installing to — or use the universal build.
              </p>
            </div>
          </div>
        )}

        <div className="dl-grid">
          {BUILDS.map((b) => {
            const isRecommended = recommended && recommended.id === b.id;
            return (
              <article
                key={b.id}
                className={`build ${isRecommended ? "recommended" : ""}`}
              >
                {isRecommended && <span className="build-badge">Your match</span>}
                <div className="build-head">
                  <span className="build-icon" aria-hidden="true">
                    {b.icon}
                  </span>
                  <div>
                    <h3 className="build-arch">{b.arch}</h3>
                    <p className="build-bits">
                      {b.bits} · {b.size}
                    </p>
                  </div>
                </div>
                <p className="build-what">{b.what}</p>
                <p className="build-detail">{b.detail}</p>
                <ul className="build-list">
                  {b.good.map((g) => (
                    <li key={g}>{g}</li>
                  ))}
                </ul>
                <div className="build-actions">
                  <a
                    className={`btn ${isRecommended ? "btn-amber" : "btn-ghost"}`}
                    href={`${LATEST}/${b.file}`}
                    download
                  >
                    Download .apk
                  </a>
                  <code className="build-file">{b.file}</code>
                </div>
              </article>
            );
          })}
        </div>

        <div className="dl-foot">
          {release === "none" && (
            <p className="dl-pending">
              ⏳ The first signed release is still being published by CI — the
              links above go live as soon as the tag build finishes.
            </p>
          )}
          <a
            className="link"
            href={`${REPO}/releases`}
            target="_blank"
            rel="noopener noreferrer"
          >
            Browse all releases &amp; checksums →
          </a>
        </div>
      </div>
    </section>
  );
}
