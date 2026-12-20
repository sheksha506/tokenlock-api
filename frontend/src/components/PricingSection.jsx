import React from 'react';
import { WHATSAPP_NUMBER, CONTACT_EMAIL } from '../samples';

export default function PricingSection() {
  const openWhatsApp = () => {
    const params = new URLSearchParams({
      phone: WHATSAPP_NUMBER,
      text: 'Hi! I tested TokenHygiene and want to request a Startup API Key (₹2,999/mo).',
    });
    const host = 'https://api.' + 'whatsapp.com';
    window.open(host + '/send?' + params.toString(), '_blank', 'noopener,noreferrer');
  };

  const openEmail = () => {
    const params = new URLSearchParams({
      view: 'cm',
      fs: '1',
      to: CONTACT_EMAIL,
      su: 'TokenHygiene Enterprise / On-Prem Inquiry',
    });
    const host = 'https://mail.' + 'google.com';
    window.open(host + '/mail/?' + params.toString(), '_blank', 'noopener,noreferrer');
  };

  return (
    <section id="pricing" className="py-16 border-t border-slate-800">
      <div className="max-w-5xl mx-auto px-4">
        <h2 className="text-2xl sm:text-3xl font-bold text-white text-center mb-3">
          Simple, Transparent Indian SaaS Pricing
        </h2>
        <p className="text-slate-400 text-center text-sm mb-10">
          Start free in the browser. Pay only when you plug our sub-5ms API into production.
        </p>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
          {/* Tier 1 */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-6 flex flex-col justify-between">
            <div>
              <h3 className="text-lg font-semibold text-white">Web Sandbox</h3>
              <p className="text-3xl font-bold text-white mt-3">
                ₹0 <span className="text-sm font-normal text-slate-400">/ forever</span>
              </p>
              <ul className="mt-6 space-y-3 text-sm text-slate-300">
                <li>✓ All 3 Indian industry modes</li>
                <li>✓ PDF uploads up to 5 MB</li>
                <li>✓ Zero disk retention</li>
              </ul>
            </div>
            <a
              href="#playground"
              className="mt-8 block text-center py-2.5 px-4 rounded-lg bg-slate-800 hover:bg-slate-700 text-white text-sm font-medium transition"
            >
              Try Free Above
            </a>
          </div>

          {/* Tier 2 */}
          <div className="bg-slate-900 border-2 border-emerald-500 rounded-xl p-6 flex flex-col justify-between relative">
            <span className="absolute -top-3 right-4 bg-emerald-500 text-slate-950 text-xs font-bold px-2.5 py-0.5 rounded-full">
              Most Popular
            </span>
            <div>
              <h3 className="text-lg font-semibold text-white">Startup API</h3>
              <p className="text-3xl font-bold text-white mt-3">
                ₹2,999 <span className="text-sm font-normal text-slate-400">/ month</span>
              </p>
              <ul className="mt-6 space-y-3 text-sm text-slate-300">
                <li>✓ 500,000 API calls / mo</li>
                <li>✓ Sub-5ms deterministic cleaning</li>
                <li>✓ Custom regex rules for your PDFs</li>
              </ul>
            </div>
            <button
              type="button"
              onClick={openWhatsApp}
              className="mt-8 w-full py-2.5 px-4 rounded-lg bg-emerald-500 hover:bg-emerald-400 text-slate-950 text-sm font-semibold transition cursor-pointer"
            >
              Request Key on WhatsApp
            </button>
          </div>

          {/* Tier 3 */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-6 flex flex-col justify-between">
            <div>
              <h3 className="text-lg font-semibold text-white">Scale / On-Prem</h3>
              <p className="text-3xl font-bold text-white mt-3">
                ₹9,999 <span className="text-sm font-normal text-slate-400">/ month</span>
              </p>
              <ul className="mt-6 space-y-3 text-sm text-slate-300">
                <li>✓ 2.5M+ API calls / mo</li>
                <li>✓ Private VPC / Docker deployment</li>
                <li>✓ Priority CTO support</li>
              </ul>
            </div>
            <button
              type="button"
              onClick={openEmail}
              className="mt-8 w-full py-2.5 px-4 rounded-lg bg-slate-800 hover:bg-slate-700 text-white text-sm font-medium transition cursor-pointer"
            >
              Contact via Email
            </button>
          </div>
        </div>
      </div>
    </section>
  );
}
