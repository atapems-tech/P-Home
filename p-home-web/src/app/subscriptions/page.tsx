"use client";

import { useEffect, useState } from "react";
import { loadData, Plan, saveData } from "@/lib/adminData";

export default function SubscriptionsPage(){
 const [rows,setRows]=useState<Plan[]>([]);
 useEffect(()=>setRows(loadData("plans")),[]);
 useEffect(()=>{if(rows.length)saveData("plans",rows)},[rows]);
 function add(){setRows(p=>[{id:`P-${p.length+1}`,name:"پلن جدید",tenants:"قراردادی",buildings:"نامحدود",price:"تماس بگیرید",status:"فعال"},...p]);}
 return <main className="simple-page"><div className="topbar"><div><p className="eyebrow">Plans & Subscriptions</p><h1>اشتراک‌ها و پلن‌ها</h1></div><button className="primary-btn" onClick={add}>تعریف پلن جدید</button></div><section className="panel"><div className="table-wrap"><table><thead><tr><th>پلن</th><th>ظرفیت Tenant</th><th>ساختمان</th><th>قیمت پایه</th><th>وضعیت</th></tr></thead><tbody>{rows.map(r=><tr key={r.id}><td><b>{r.name}</b></td><td>{r.tenants}</td><td>{r.buildings}</td><td>{r.price}</td><td><span className={`badge ${r.status==="فعال"?"active":"pending"}`}>{r.status}</span></td></tr>)}</tbody></table></div></section></main>;
}
