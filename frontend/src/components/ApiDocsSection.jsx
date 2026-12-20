import React, { useState } from 'react';

export default function ApiDocsSection() {
  const [tab, setTab] = useState('curl');
  const [copied, setCopied] = useState(false);

  const host = typeof window !== 'undefined' ? window.location.origin : 'https://onrender.com';

  const curlSnippet = [
    `curl -X POST ${host}/api/v1/clean-file \\`,
    `  -H "X-API-Key: th_live_your_api_key" \\`,
    `  -F "file=@gst_invoice.pdf" \\`,
    `  -F "mode=auto"`,
  ].join('\n');

  const pythonSnippet = [
    `import requests`,
    ``,
    `# 1. Clean PDF or messy text in <3ms before calling your LLM`,
    `res = requests.post(`,
    `    "${host}/api/v1/clean-file",`,
    `    headers={"X-API-Key": "th_live_your_api_key"},`,
    `    files={"file": open("gst_invoice.pdf", "rb")},`,
    `    data={"mode": "auto"}`,
    `).json()`,
    ``,
    `# 2. Send res["cleanedText"] to OpenAI, Gemini, or Claude`,
    `print(res["cleanedText"])`,
  ].join('\n');

  const nodeSnippet = [
    `const form = new FormData();`,
    `form.append("text", rawMessyEmailOrInvoice);`,
    `form.append("mode", "auto");`,
    ``,
    `const res = await fetch("${host}/api/v1/clean", {`,
    `  method: "POST",`,
    `  headers: {`,
    `    "Content-Type": "application/json",`,
    `    "X-API-Key": "th_live_your_api_key"`,
    `  },`,
    `  body: JSON.stringify({ text: rawMessyEmailOrInvoice, mode: "auto" })`,
    `}).then((r) => r.json());`,
    ``,
    `console.log(res.cleanedText);`,
  ].join('\n');

  const snippets = {
    curl: curlSnippet,
    python: pythonSnippet,
    node: nodeSnippet,
  };

  const handleCopy = () => {
    navigator.clipboard.writeText(snippets[tab]);
    setCopied(true);
    setTimeout(() => setCopied(false), 1800);
  };

  return (
    <section id="docs" className="py-16 border-t border-slate-800">
      <div className="max-w-5xl mx-auto px-4">
        <div className="text-center mb-10">
          <h2 className="text-2xl sm:text-3xl font-bold text-white">
            Plug Into Any LLM Pipeline in 2 Minutes
          </h2>
          <p className="text-slate-400 text-sm mt-2">
            You keep your own OpenAI, Gemini, or Claude keys. Call our REST API first to strip noise and lock entities.
          </p>
        </div>

        {/* Capacity & Limits Bar */}
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 mb-8">
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 text-center">
            <p className="text-xs text-slate-400 uppercase">Max PDF Capacity</p>
            <p className="text-lg font-bold text-emerald-400 mt-1">5 MB / PDF</p>
            <p className="text-xs text-slate-500 mt-0.5">~60–100 pages (300k chars)</p>
          </div>
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 text-center">
            <p className="text-xs text-slate-400 uppercase">Supported Formats</p>
            <p className="text-lg font-bold text-white mt-1">PDF, HTML, CSV, TXT</p>
            <p className="text-xs text-slate-500 mt-0.5">Text-based PDFs &amp; EML</p>
          </div>
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 text-center">
            <p className="text-xs text-slate-400 uppercase">API Throughput</p>
            <p className="text-lg font-bold text-white mt-1">120 Req / Min</p>
            <p className="text-xs text-slate-500 mt-0.5">Concurrent Virtual Threads</p>
          </div>
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 text-center">
            <p className="text-xs text-slate-400 uppercase">Data Retention</p>
            <p className="text-lg font-bold text-emerald-400 mt-1">0 Bytes Saved</p>
            <p className="text-xs text-slate-500 mt-0.5">100% RAM / Zero Disk</p>
          </div>
        </div>

        {/* Code Example Card */}
        <div className="bg-slate-900 border border-slate-800 rounded-2xl overflow-hidden">
          <div className="flex items-center justify-between px-4 py-3 bg-slate-950 border-b border-slate-800">
            <div className="flex gap-2">
              {['curl', 'python', 'node'].map((lang) => (
                <button
                  key={lang}
                  type="button"
                  onClick={() => setTab(lang)}
                  className={`px-3 py-1 rounded-md text-xs font-semibold uppercase cursor-pointer ${
                    tab === lang
                      ? 'bg-emerald-500 text-slate-950'
                      : 'bg-slate-800 text-slate-300 hover:bg-slate-700'
                  }`}
                >
                  {lang}
                </button>
              ))}
            </div>
            <button
              type="button"
              onClick={handleCopy}
              className="text-xs text-slate-300 hover:text-white bg-slate-800 px-3 py-1 rounded-md cursor-pointer"
            >
              {copied ? 'Copied!' : 'Copy Code'}
            </button>
          </div>
          <pre className="p-5 text-xs sm:text-sm font-mono text-emerald-300 overflow-x-auto leading-relaxed">
            <code>{snippets[tab]}</code>
          </pre>
        </div>
      </div>
    </section>
  );
}
