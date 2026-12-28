"use client";

import { useEffect, useMemo, useState } from "react";
import { Building, loadData, saveData } from "@/lib/adminData";

export default function BuildingsPage() {
  const [rows,setRows]=useState<Building[]>([]);
  const [query,setQuery]=useState("");
  useEffect(()=>setRows(loadData("buildings")),[]);
  useEffect(()=>{ if(rows.length) saveData("buildings",rows); },[rows]);
  const visible=useMemo(()=>rows.filter(r=>`${r.name} ${r.tenant}`.includes(query)),[rows,query]);
  function add(){ setRows(p=>[{id:`B-${8050+p.length}`,name:"ساختمان جدید",tenant:"بدون Tenant",units:0,occupancy:0,status:"فعال"},...p]);}
  return <main className="simple-page"><div className="topbar"><div><p className="eyebrow">ثبت ساختمان‌ها</p><h1>Building Registry</h1></div><button className="primary-btn" onClick={add}>+ ساختمان جدید</button></div>
    <section className="panel"><div className="toolbar"><input className="search" value={query} onChange={e=>setQuery(e.target.value)} placeholder="جستجوی ساختمان یا Tenant..." /><button className="secondary-btn">فیلتر منطقه</button></div>
    {visible.length===0?<div className="empty-state">ساختمانی یافت نشد.</div>:<div className="table-wrap"><table><thead><tr><th>شناسه</th><th>نام ساختمان</th><th>Tenant</th><th>واحد</th><th>اشغال</th><th>وضعیت</th></tr></thead><tbody>{visible.map(r=><tr key={r.id}><td>{r.id}</td><td><b>{r.name}</b></td><td>{r.tenant}</td><td>{r.units}</td><td>{r.occupancy}%</td><td><span className={`badge ${r.status==="فعال"?"active":"pending"}`}>{r.status}</span></td></tr>)}</tbody></table></div>}
  </section></main>;
}
