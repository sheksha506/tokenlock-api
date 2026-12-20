import React, { useState } from 'react';
import { SAMPLES } from './samples';
import Navbar from './components/Navbar';
import ResultsPanel from './components/ResultsPanel';
import ApiDocsSection from './components/ApiDocsSection';
import PricingSection from './components/PricingSection';

export default function App() {
  const [selectedTab, setSelectedTab] = useState('ecommerce');
  const [mode, setMode] = useState('auto');
  const [inputText, setInputText] = useState(SAMPLES.ecommerce.text);
  const [selectedFile, setSelectedFile] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [result, setResult] = useState(null);

  const handleSelectSample = (key) => {
    setSelectedTab(key);
    setSelectedFile(null);
    setInputText(SAMPLES[key].text);
    setResult(null);
    setError('');
  };

  const handleFileChange = (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (file.size > 5 * 1024 * 1024) {
      setError('Maximum file size is 5 MB.');
      return;
    }
    setSelectedFile(file);
    setError('');
  };

  const handleRunHygiene = async () => {
    setLoading(true);
    setError('');
    try {
      let response;
      if (selectedFile) {
        const formData = new FormData();
        formData.append('file', selectedFile);
        formData.append('mode', mode);
        response = await fetch('/api/v1/playground/clean-file', { method: 'POST', body: formData });
      } else {
        response = await fetch('/api/v1/playground/clean', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ text: inputText, mode }),
        });
      }
      const data = await response.json();
      if (!response.ok) throw new Error(data.message || 'Failed to process input.');
      setResult(data);
    } catch (err) {
      setError(err.message || 'Server error while cleaning data.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-slate-950 text-slate-100 font-sans">
      <Navbar />

      <section className="max-w-5xl mx-auto px-4 pt-14 pb-10 text-center">
        <div className="inline-flex items-center gap-2 text-xs bg-slate-900 border border-slate-800 text-emerald-400 px-3 py-1 rounded-full mb-5">
          <span>Deterministic Token Hygiene</span> &bull; <span>Sub-3ms Latency</span> &bull; <span>Zero Disk Storage</span>
        </div>
        <h1 className="text-4xl sm:text-6xl font-extrabold tracking-tight leading-tight">
          Feed Lean, Entity-Locked Data <span className="text-emerald-400">Into Every LLM Call.</span>
        </h1>
        <p className="mt-5 text-lg text-slate-400 max-w-2xl mx-auto">
          Purge HTML wrappers, GST table noise, and WhatsApp chat clutter in milliseconds—backed by multiset verification so zero GSTINs, PANs, Order IDs, or rupee figures ever drop.
        </p>
      </section>

      <section id="playground" className="max-w-6xl mx-auto px-4 pb-16">
        <div className="bg-slate-900 border border-slate-800 rounded-2xl p-5 sm:p-8 shadow-2xl">
          <div className="flex flex-wrap items-center justify-between gap-3 pb-5 border-b border-slate-800">
            <div className="flex flex-wrap gap-2">
              {Object.entries(SAMPLES).map(([key, item]) => (
                <button
                  key={key}
                  onClick={() => handleSelectSample(key)}
                  className={`px-3.5 py-2 rounded-lg text-sm font-medium cursor-pointer ${
                    selectedTab === key && !selectedFile
                      ? 'bg-emerald-500 text-slate-950 font-semibold'
                      : 'bg-slate-800 text-slate-300 hover:bg-slate-700'
                  }`}
                >
                  {item.label}
                </button>
              ))}
            </div>
            <div className="flex items-center gap-3">
              <label className="cursor-pointer bg-slate-800 hover:bg-slate-700 border border-slate-700 text-slate-200 text-sm px-3.5 py-2 rounded-lg">
                <span>{selectedFile ? `File: ${selectedFile.name}` : 'Upload PDF / CSV / HTML / TXT (Max 5 MB)'}</span>
                <input
                  type="file"
                  accept=".pdf,.txt,.html,.htm,.eml,.csv"
                  onChange={handleFileChange}
                  className="hidden"
                />
              </label>
              {selectedFile && (
                <button
                  onClick={() => setSelectedFile(null)}
                  className="text-xs text-rose-400 hover:underline cursor-pointer"
                >
                  Clear
                </button>
              )}
            </div>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6 mt-6">
            <div>
              <div className="flex items-center justify-between mb-2">
                <label className="text-xs font-semibold uppercase text-slate-400">1. Raw Messy Input</label>
                <select
                  value={mode}
                  onChange={(e) => setMode(e.target.value)}
                  className="bg-slate-800 border border-slate-700 text-xs rounded-md px-2.5 py-1 text-slate-200"
                >
                  <option value="auto">Mode: Auto-Detect</option>
                  <option value="ecommerce">Mode: E-Commerce HTML</option>
                  <option value="fintech">Mode: Fintech / GST OCR</option>
                  <option value="transcript">Mode: WhatsApp / Chat</option>
                  <option value="csv">Mode: Structured CSV</option>
                  <option value="generic">Mode: Generic Prose</option>
                </select>
              </div>
              {selectedFile ? (
                <div className="h-64 rounded-xl bg-slate-950 border border-slate-800 flex flex-col items-center justify-center p-6 text-center">
                  <p className="font-semibold text-emerald-400">{selectedFile.name}</p>
                  <p className="text-xs text-slate-400 mt-1">
                    {(selectedFile.size / 1024).toFixed(1)} KB &bull; Processed strictly in RAM
                  </p>
                </div>
              ) : (
                <textarea
                  value={inputText}
                  onChange={(e) => setInputText(e.target.value)}
                  className="w-full h-64 rounded-xl bg-slate-950 border border-slate-800 p-4 text-sm font-mono text-slate-200 focus:outline-none focus:border-emerald-500"
                />
              )}
              <button
                onClick={handleRunHygiene}
                disabled={loading || (!selectedFile && !inputText.trim())}
                className="mt-4 w-full bg-emerald-500 hover:bg-emerald-400 disabled:opacity-50 text-slate-950 font-bold py-3 rounded-xl cursor-pointer"
              >
                {loading ? 'Running Hygiene Engine...' : 'Clean & Calculate Token Savings'}
              </button>
              {error && (
                <p className="mt-3 text-sm text-rose-400 bg-rose-950/50 border border-rose-800 px-3 py-2 rounded-lg">
                  {error}
                </p>
              )}
            </div>

            <ResultsPanel result={result} />
          </div>
        </div>
      </section>

      <ApiDocsSection />
      <PricingSection />
    </div>
  );
}
