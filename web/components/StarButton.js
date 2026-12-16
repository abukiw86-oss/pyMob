"use client";

import { useEffect, useState } from "react";

const STAR_URL = "https://github.com/abukiw86-oss/pyMob/starring";

/** GitHub star button — links to the repo and shows a live star count. */
export default function StarButton({ large = false }) {
  const [stars, setStars] = useState(null);

  useEffect(() => {
    let alive = true;
    fetch("https://api.github.com/repos/abukiw86-oss/pyMob")
      .then((r) => (r.ok ? r.json() : null))
      .then((data) => {
        if (alive && data && typeof data.stargazers_count === "number") {
          setStars(data.stargazers_count);
        }
      })
      .catch(() => {});
    return () => {
      alive = false;
    };
  }, []);

  return (
    <a
      href={STAR_URL}
      target="_blank"
      rel="noopener noreferrer"
      className={`btn btn-star ${large ? "btn-lg" : ""}`}
      aria-label="Star PyMob on GitHub"
    >
      <svg viewBox="0 0 24 24" width="16" height="16" aria-hidden="true">
        <path
          d="M12 2.6l2.9 5.9 6.5.9-4.7 4.6 1.1 6.5L12 17.4l-5.8 3.1 1.1-6.5L2.6 9.4l6.5-.9z"
          fill="currentColor"
        />
      </svg>
      Star
      <span className="btn-star-count">
        {stars === null ? "…" : stars.toLocaleString()}
      </span>
    </a>
  );
}
