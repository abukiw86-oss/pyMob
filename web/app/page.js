import Reveal from "../components/Reveal";
import DownloadSection from "../components/DownloadSection";
import StarButton from "../components/StarButton";

const REPO = "https://github.com/abukiw86-oss/pyMob";

const FEATURES = [
  {
    icon: "⌨️",
    title: "Code editor",
    text: "CodeMirror with Python syntax highlighting, line numbers, undo/redo and free two-way scrolling. Opens 2 MB / 1500+ line files without freezing.",
  },
  {
    icon: "▶️",
    title: "Real Python 3.11",
    text: "Every Run starts a fresh interpreter, streams output into the console, and shows errors with line numbers. Stop interrupts instantly.",
  },
  {
    icon: "🤖",
    title: "CS1 robot worlds",
    text: "cs1robots, cs1graphics, cs1media and easygui ship inside — plus 40+ bundled .wld worlds rendered live on a canvas.",
  },
  {
    icon: "📁",
    title: "Projects & folders",
    text: "Folder-based projects with create, rename and delete, empty folders you can fill, import/export through the system file picker.",
  },
  {
    icon: "🔗",
    title: "Open with PyMob",
    text: "Double-tap a .py file in any file manager or share sheet — it opens in a dedicated project without touching the original.",
  },
  {
    icon: "📴",
    title: "Fully offline",
    text: "No account, no server, no internet after install. The interpreter, the library and the worlds all live on the phone.",
  },
];

const STEPS = [
  {
    title: "Download the right APK",
    text: "Use the download section above. Your phone's architecture is detected automatically; if it is not, every build is described in detail.",
  },
  {
    title: "Allow installing unknown apps",
    text: "Android asks once: “For your security, your phone is not allowed to install unknown apps from this source.” Tap Settings → Allow from this source, then come back.",
  },
  {
    title: "Open the file and tap Install",
    text: "Pull down the notification, tap the downloaded .apk and confirm. It installs next to nothing else — no launcher icons beyond PyMob.",
  },
  {
    title: "First launch takes ~10–20 s",
    text: "Chaquopy unpacks the bundled Python runtime on first start. Later launches are instant. Give it a moment the first time.",
  },
];

const SPECS = [
  ["Android", "8.0 (API 26) or newer"],
  ["CPU", "ARMv7 · ARM64 · x86_64"],
  ["Storage", "~100 MB free"],
  ["Network", "not required at runtime"],
];

function CodeMock() {
  return (
    <div className="hero-visual" aria-hidden="true">
      <div className="editor-card">
        <div className="editor-bar">
          <span className="dot dot-r" />
          <span className="dot dot-y" />
          <span className="dot dot-g" />
          <span className="editor-file">main.py</span>
        </div>
        <pre className="editor-code">
          <code>
            <span className="ln">1</span>
            <span className="kw">from</span> cs1robots <span className="kw">import</span> *{"\n"}
            <span className="ln">2</span>
            {"\n"}
            <span className="ln">3</span>
            <span className="fn">load_world</span>(<span className="str">&quot;vault_run.wld&quot;</span>){"\n"}
            <span className="ln">4</span>
            hubo = <span className="cls">Robot</span>(){"\n"}
            <span className="ln">5</span>
            hubo.<span className="fn">set_trace</span>(<span className="str">&quot;blue&quot;</span>){"\n"}
            <span className="ln">6</span>
            {"\n"}
            <span className="ln">7</span>
            <span className="kw">while not</span> hubo.<span className="fn">front_is_clear</span>():{"\n"}
            <span className="ln">8</span>
            {"    "}hubo.<span className="fn">move</span>(){"\n"}
            <span className="ln">9</span>
            <span className="com"># traced on the world canvas</span>
            <span className="caret" />
          </code>
        </pre>
      </div>
      <div className="hero-glow" />
    </div>
  );
}

export default function Home() {
  return (
    <main>
      <nav className="nav">
        <div className="wrap nav-inner">
          <a className="brand" href="#top">
            <span className="brand-mark">Py</span>
            <span className="brand-name">PyMob</span>
          </a>
          <div className="nav-actions">
            <a className="nav-link" href="#features">
              Features
            </a>
            <a className="nav-link" href="#install">
              Install
            </a>
            <a
              className="nav-link nav-repo"
              href={REPO}
              target="_blank"
              rel="noopener noreferrer"
            >
              GitHub ↗
            </a>
            <StarButton />
          </div>
        </div>
      </nav>

      <header className="hero" id="top">
        <div className="wrap hero-grid">
          <div className="hero-copy">
            <p className="kicker">
              <span className="pulse" /> offline · python 3.11 · android
            </p>
            <h1 className="h1">
              Your CS1 lab, <span className="amber">in your pocket.</span>
            </h1>
            <p className="lead">
              PyMob is a compact Python IDE for first-year CS students. It
              bundles CPython 3.11 with the course stack —{" "}
              <code className="inline-code">cs1robots</code>,{" "}
              <code className="inline-code">cs1graphics</code>,{" "}
              <code className="inline-code">cs1media</code> and{" "}
              <code className="inline-code">easygui</code> — plus 40+ robot
              worlds. Write, run and debug assignments on a phone, with no
              laptop and no internet connection.
            </p>
            <div className="cta-row">
              <a className="btn btn-amber btn-lg" href="#download">
                ⬇ Download APK
              </a>
              <a
                className="btn btn-ghost btn-lg"
                href={REPO}
                target="_blank"
                rel="noopener noreferrer"
              >
                View source
              </a>
              <StarButton large />
            </div>
            <div className="stats">
              <div className="stat">
                <b>3.11</b>
                <span>CPython</span>
              </div>
              <div className="stat">
                <b>40+</b>
                <span>.wld worlds</span>
              </div>
              <div className="stat">
                <b>2 MB</b>
                <span>files OK</span>
              </div>
              <div className="stat">
                <b>0</b>
                <span>network needed</span>
              </div>
            </div>
          </div>
          <CodeMock />
        </div>
      </header>

      <section className="section" id="features">
        <div className="wrap">
          <Reveal>
            <div className="section-head">
              <p className="section-kicker">// what it does</p>
              <h2 className="section-title">Everything the course needs</h2>
              <p className="section-sub">
                A tool shaped around first-year assignments — not a shrunken
                desktop IDE.
              </p>
            </div>
          </Reveal>
          <div className="feature-grid">
            {FEATURES.map((f, i) => (
              <Reveal key={f.title} delay={i * 60}>
                <article className="card">
                  <span className="card-icon" aria-hidden="true">
                    {f.icon}
                  </span>
                  <h3>{f.title}</h3>
                  <p>{f.text}</p>
                </article>
              </Reveal>
            ))}
          </div>
        </div>
      </section>

      <DownloadSection />

      <section className="section section-alt" id="install">
        <div className="wrap">
          <Reveal>
            <div className="section-head">
              <p className="section-kicker">// install</p>
              <h2 className="section-title">How to install</h2>
              <p className="section-sub">
                Four steps, about a minute. The same key signs every release,
                so updates install over the old app without losing projects.
              </p>
            </div>
          </Reveal>
          <ol className="steps">
            {STEPS.map((s, i) => (
              <Reveal key={s.title} delay={i * 70}>
                <li className="step">
                  <span className="step-num">{i + 1}</span>
                  <div>
                    <h3>{s.title}</h3>
                    <p>{s.text}</p>
                  </div>
                </li>
              </Reveal>
            ))}
          </ol>
          <Reveal>
            <div className="note">
              <b>Why “unknown apps”?</b> Android blocks APKs from outside the
              Play Store by default. Allowing your browser to install them is a
              one-time, per-source setting — the permission can be switched off
              again right after installing. PyMob requests no dangerous
              permissions beyond storage on older Android versions.
            </div>
          </Reveal>
        </div>
      </section>

      <section className="section" id="requirements">
        <div className="wrap">
          <Reveal>
            <div className="section-head">
              <p className="section-kicker">// requirements</p>
              <h2 className="section-title">What you need</h2>
            </div>
            <dl className="req-strip">
              {SPECS.map(([k, v]) => (
                <div className="req" key={k}>
                  <dt>{k}</dt>
                  <dd>{v}</dd>
                </div>
              ))}
            </dl>
          </Reveal>
        </div>
      </section>

      <footer className="footer">
        <div className="wrap footer-inner">
          <div className="footer-brand">
            <span className="brand-mark">Py</span>
            <div>
              <b>PyMob</b>
              <p>Offline Python IDE for CS1 students.</p>
            </div>
          </div>
          <div className="footer-links">
            <a href={REPO} target="_blank" rel="noopener noreferrer">
              GitHub repository
            </a>
            <a href={`${REPO}/releases`} target="_blank" rel="noopener noreferrer">
              Releases
            </a>
            <a href={`${REPO}/blob/main/README.md`} target="_blank" rel="noopener noreferrer">
              Documentation
            </a>
            <StarButton />
          </div>
          <p className="footer-note">
            Built with Kotlin, Jetpack Compose and Chaquopy · editor by CodeMirror
          </p>
        </div>
      </footer>
    </main>
  );
}
