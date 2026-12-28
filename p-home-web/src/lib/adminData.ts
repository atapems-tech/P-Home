export type Tenant = { id: string; name: string; units: number; buildings: number; status: "فعال" | "در انتظار" | "تعلیق"; joinedAt: string };
export type Building = { id: string; name: string; tenant: string; units: number; occupancy: number; status: "فعال" | "تعلیق" };
export type Member = { id: string; name: string; email: string; role: string; scope: string; status: "فعال" | "تعلیق" };
export type Plan = { id: string; name: string; tenants: string; buildings: string; price: string; status: "فعال" | "غیرفعال" };
export type AuditEvent = { id: string; time: string; action: string; target: string; actor: string; status: "موفق" | "نیازمند بررسی" };

export const seed = {
  tenants: [
    { id:"T-1048", name:"مجتمع نگین", units:243, buildings:12, status:"فعال", joinedAt:"۱۴۰۴/۱۰/۲۸" },
    { id:"T-1047", name:"مدیریت آسمان", units:180, buildings:7, status:"فعال", joinedAt:"۱۴۰۴/۱۰/۲۵" },
    { id:"T-1046", name:"پروژه سپهر", units:96, buildings:4, status:"در انتظار", joinedAt:"۱۴۰۴/۱۰/۲۱" },
  ] as Tenant[],
  buildings: [
    { id:"B-8041", name:"برج نگین شمالی", tenant:"مجتمع نگین", units:48, occupancy:86, status:"فعال" },
    { id:"B-8040", name:"برج آسمان ۲", tenant:"مدیریت آسمان", units:32, occupancy:92, status:"فعال" },
  ] as Building[],
  members: [
    { id:"U-01", name:"مدیر سیستم", email:"admin@phome.local", role:"سوپرادمین پلتفرم", scope:"تمامی Tenantها", status:"فعال" },
    { id:"U-02", name:"پشتیبان محدود", email:"support@phome.local", role:"پشتیبانی محدود", scope:"دسترسی زمان‌دار", status:"فعال" },
  ] as Member[],
  plans: [
    { id:"P-01", name:"پایه", tenants:"۹۹", buildings:"۵", price:"۱٬۲۹۰٬۰۰۰", status:"فعال" },
    { id:"P-02", name:"حرفه‌ای", tenants:"نامحدود", buildings:"۲۰", price:"۳٬۹۸۰٬۰۰۰", status:"فعال" },
  ] as Plan[],
  audits: [
    { id:"A-01", time:"۱۴۰۴/۱۰/۲۸ ۱۵:۲۲", action:"تغییر وضعیت Tenant", target:"T-1048", actor:"علی رضایی", status:"موفق" },
    { id:"A-02", time:"۱۴۰۴/۱۰/۲۸ ۱۴:۰۸", action:"ورود حساس", target:"Platform", actor:"مدیر سیستم", status:"موفق" },
  ] as AuditEvent[],
};

export function loadData<K extends keyof typeof seed>(key: K): (typeof seed)[K] {
  if (typeof window === "undefined") return seed[key];
  const raw = localStorage.getItem(`phome-${key}`);
  if (!raw) return seed[key];
  try { return JSON.parse(raw) as (typeof seed)[K]; } catch { return seed[key]; }
}

export function saveData<K extends keyof typeof seed>(key: K, value: (typeof seed)[K]) {
  localStorage.setItem(`phome-${key}`, JSON.stringify(value));
}
