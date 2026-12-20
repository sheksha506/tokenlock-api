import React from 'react';
import { WHATSAPP_NUMBER } from '../samples';

export default function Navbar() {
  const openWhatsApp = () => {
    const params = new URLSearchParams({
      phone: WHATSAPP_NUMBER,
      text: 'Hi! I tested TokenHygiene and want to request a Production API Key.',
    });
    const host = 'https://api.' + 'whatsapp.com';
    window.open(host + '/send?' + params.toString(), '_blank', 'noopener,noreferrer');
  };

  return (
    <header className="border-b border-slate-800 bg-slate-950/90 sticky top-0 z-20">
      <div className="max-w-6xl mx-auto px-4 py-4 flex items-center justify-between">
        <div className="flex items-center gap-2">
          <span className="h-8 w-8 rounded-lg bg-emerald-500/20 border border-emerald-500/40 flex items-center justify-center text-emerald-400 font-bold">
            TH
          </span>
          <span className="font-bold text-lg text-white">TokenHygiene</span>
          <span className="hidden sm:inline-block text-xs bg-emerald-500/10 text-emerald-400 border border-emerald-500/30 px-2 py-0.5 rounded-full">
            Zero-Storage Java 21
          </span>
        </div>
        <div className="flex items-center gap-4 text-sm">
          <a href="#playground" className="text-slate-300 hover:text-white">Playground</a>
          <a href="#pricing" className="text-slate-300 hover:text-white">Pricing</a>
          <button
            type="button"
            onClick={openWhatsApp}
            className="bg-emerald-500 hover:bg-emerald-400 text-slate-950 font-semibold px-4 py-2 rounded-lg cursor-pointer"
          >
            Get API Key
          </button>
        </div>
      </div>
    </header>
  );
}
