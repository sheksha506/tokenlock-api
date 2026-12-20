import React, { useState } from 'react';

export default function ResultsPanel({ result }) {
  const [monthlyCalls, setMonthlyCalls] = useState(1000000);
  const [currency, setCurrency] = useState('INR');
  const [copied, setCopied] = useState(false);

  const scaleFactor = monthlyCalls / 1000000;
  const scaledSavings = result
    ? currency === 'INR'
      ? Math.round(result.estimatedInrSavedPerMillionCalls * scaleFactor)
      : (result.estimatedUsdSavedPerMillionCalls * scaleFactor).toFixed(2)
    : 0;

  return (
    <div>
      <div className="flex items-center justify-between mb-2">
        <label className="text-xs font-semibold uppercase text-slate-400">
          2. Lean Output {result ? `(${result.detectedMode})` : ''}
        </label>
        {result && (
          <button
            onClick={() => {
              navigator.clipboard.writeText(result.cleanedText);
              setCopied(true);
              setTimeout(() => setCopied(false), 1500);
            }}
            className="text-xs bg-slate-800 px-2.5 py-1 rounded text-slate-200 hover:bg-slate-700"
          >
            {copied ? 'Copied!' : 'Copy'}
          </button>
        )}
      </div>

      <pre className="w-full h-64 overflow-auto rounded-xl bg-slate-950 border border-slate-800 p-4 text-sm font-mono text-emerald-300 whitespace-pre-wrap">
        {result
          ? result.cleanedText
          : 'Click "Clean & Calculate Token Savings" to see exact BPE token reduction...'}
      </pre>

      {result && (
        <div className="mt-4 space-y-3">
          <div className="grid grid-cols-3 gap-2 text-center bg-slate-950 border border-slate-800 rounded-xl p-3">
            <div>
              <p className="text-xs text-slate-400">Tokens</p>
              <p className="font-bold">
                {result.rawTokens} &rarr; <span className="text-emerald-400">{result.cleanedTokens}</span>
              </p>
            </div>
            <div>
              <p className="text-xs text-slate-400">Cost Cut</p>
              <p className="font-bold text-emerald-400">-{result.reductionPercent}%</p>
            </div>
            <div>
              <p className="text-xs text-slate-400">Latency</p>
              <p className="font-bold">{result.processingTimeMs} ms</p>
            </div>
          </div>

          <div className="bg-slate-950 border border-slate-800 rounded-xl p-4">
            <div className="flex justify-between text-xs text-slate-400 mb-1">
              <span>Volume: {monthlyCalls.toLocaleString()} calls/mo</span>
              <button
                onClick={() => setCurrency(currency === 'INR' ? 'USD' : 'INR')}
                className="text-emerald-400 underline"
              >
                Switch to {currency === 'INR' ? 'USD' : 'INR'}
              </button>
            </div>
            <input
              type="range"
              min={100000}
              max={10000000}
              step={100000}
              value={monthlyCalls}
              onChange={(e) => setMonthlyCalls(Number(e.target.value))}
              className="w-full accent-emerald-500 cursor-pointer"
            />
            <div className="flex justify-between items-center mt-2">
              <span className="text-xs text-slate-400">Estimated Monthly Savings:</span>
              <span className="text-xl font-extrabold text-emerald-400">
                {currency === 'INR'
                  ? `₹${Number(scaledSavings).toLocaleString('en-IN')}`
                  : `$${scaledSavings}`}
              </span>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
