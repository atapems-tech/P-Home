"use client";

import { useEffect, useMemo, useState } from "react";
import { loadData, saveData, Tenant } from "@/lib/adminData";

export default function TenantsPage() {
  const [rows, setRows] = useState<Tenant[]>([]);
  const [query, setQuery] = useState("");
  const [ready, setReady] = useState(false);
  useEffect(() => { setRows(loadData("tenants")); setReady(true); }, []);
  useEffect(() => { if (ready) saveData("tenants", rows); }, [rows, ready]);
  const visible = useMemo(() => rows.filter(r => `${r.id} ${r.name}`.includes(query)), [rows, query]);

  function addTenant() {
    const id = `T-${1049 + rows.length}`;
    setRows(prev => [{ id, name:"Tenant جدید", units:0, buildings:0, status:"در انتظار", joinedAt:"جدید" }, ...prev]);
  }
  function remove(id: string) { if (confirm("این Tenant حذف شود؟")) setRows(prev => prev.filter(r => r.id !== id)); }

  return <main className="simple-page">
    <div className="topbar"><div><p className="eyebrow">مدیریت مشتریان</p><h1>مشتریان و Tenantها</h1></div><button className="primary-btn" onClick={addTenant}>+ ایجاد Tenant</button></div>
    <section className="panel">
      <div className="toolbar"><input className="search" value={query} onChange={e => setQuery(e.target.value)} placeholder="جستجوی نام یا شناسه..." /><div className="page-actions"><button className="secondary-btn">فیلتر</button><button className="secondary-btn" onClick={() => document.dispatchEvent(new CustomEvent("phome-export"))}>خروجی CSV</button></div></div>
      {!ready ? <div className="state">در حال بارگذاری…</div> : visible.length === 0 ? <div className="empty-state">Tenantی یافت نشد.</div> :
      <div className="table-wrap"><table><thead><tr><th>شناسه</th><th>نام سازمان</th><th>واحدها</th><th>ساختمان‌ها</th><th>وضعیت</th><th>تاریخ ایجاد</th><th></th></tr></thead><tbody>
        {visible.map(r => <tr key={r.id}><td>{r.id}</td><td><b>{r.name}</b></td><td>{r.units}</td><td>{r.buildings}</td><td><span className={`badge ${r.status === "فعال" ? "active" : "pending"}`}>{r.status}</span></td><td>{r.joinedAt}</td><td><button className="row-action" onClick={() => remove(r.id)}>حذف</button></td></tr>)}
      </tbody></table></div>}
    </section>
  </main>;
}
