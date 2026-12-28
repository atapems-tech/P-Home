"use client";

import { useEffect, useState } from "react";
import { AuditEvent, loadData } from "@/lib/adminData";

export default function AuditPage(){
 const [rows,setRows]=useState<AuditEvent[]>([]);
 useEffect(()=>setRows(loadData("audits")),[]);
 return <main className="simple-page"><div className="topbar"><div><p className="eyebrow">Audit & Security</p><h1>رخدادها و امنیت</h1></div><button className="secondary-btn" onClick={()=>setRows([])}>پاک کردن نمای فعلی</button></div><section className="panel">{rows.length===0?<div className="empty-state">رخدادی برای نمایش وجود ندارد.</div>:<div className="table-wrap"><table><thead><tr><th>زمان</th><th>عملیات</th><th>هدف</th><th>کاربر</th><th>وضعیت</th></tr></thead><tbody>{rows.map(r=><tr key={r.id}><td>{r.time}</td><td>{r.action}</td><td>{r.target}</td><td>{r.actor}</td><td><span className={`badge ${r.status==="موفق"?"active":"pending"}`}>{r.status}</span></td></tr>)}</tbody></table></div>}</section></main>;
}
