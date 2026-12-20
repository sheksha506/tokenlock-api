export const PRESET_SAMPLES = {
  ecommerce: {
    label: 'D2C Support Ticket (HTML)',
    mode: 'auto',
    text: `<div class="ticket-thread" id="tkt-99281">
  <header>Support Portal - Ticket #99281 | Confidentiality Notice: This email and any attachments are confidential.</header>
  <p>Hi Support Team,</p>
  <p>I am writing regarding my recent order <strong>#IND-99281A</strong>.   Delhivery tracking shows it has been stuck in transit for 3 days!    Please check urgently and update me.</p>
  <p>Thank you very much for your help and support!</p>
  <footer>Sent from my iPhone | © 2026 ShopFast India Pvt Ltd. All Rights Reserved. Privacy Policy | Terms of Service</footer>
</div>
On Mon, Dec 20, 2026 at 10:15 AM Support <care@shopfast.in> wrote:
> Your ticket #99281 has been received by our automated system.`
  },
  fintech: {
    label: 'Indian GST Invoice (OCR)',
    mode: 'auto',
    text: `======================================================================
TAX INVOICE - ORIGINAL FOR RECIPIENT
======================================================================
GSTIN: 29AABCU9603R1ZM          PAN: AABCU9603R
STATE CODE: 29-KARNATAKA        Invoice No: INV/2026-27/08841
----------------------------------------------------------------------
Billed To: M/s TechNova Solutions Pvt Ltd, Brookefield, Bengaluru - 560037
----------------------------------------------------------------------
Sr   Description of Goods        HSN      Qty      Rate        Amount
1    Cloud Server Management     998315   1     50,000.00    50,000.00
----------------------------------------------------------------------
                                          CGST @ 9%           4,500.00
                                          SGST @ 9%           4,500.00
                                          Grand Total:    INR 59,000.00
======================================================================
Computer Generated Invoice - Subject to Bengaluru Jurisdiction
Page 1 of 1`
  },
  transcript: {
    label: 'WhatsApp / Hinglish Chat',
    mode: 'auto',
    text: `[20/12/26, 2:14:05 PM] System: Messages and calls are end-to-end encrypted. No one outside of this chat, not even WhatsApp, can read or listen to them.
[20/12/26, 2:14:32 PM] +91 98765 43210: Hello ji, um basically I wanted to ask what is the EMI amount for 2 lakh personal loan?
[20/12/26, 2:15:01 PM] +91 98765 43210: <Media omitted>
[20/12/26, 2:15:18 PM] +91 98765 43210: Actually mera CIBIL score around 760 hai, please check.`
  }
};

export const SAMPLES = PRESET_SAMPLES;
export const WHATSAPP_NUMBER = '919391193968';
export const CONTACT_EMAIL = 'shekshavali278@gmail.com';
export const CONTACT_INFO = {
  whatsappNumber: WHATSAPP_NUMBER,
  email: CONTACT_EMAIL,
};
