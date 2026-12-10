# Smoke test for the business rules. Run against a FRESH database (delete backend/data first), backend on :8081.
# Needs a small file named letter.pdf in the current folder, e.g.:  printf "%%PDF-1.4\n%%%%EOF\n" > letter.pdf
import json, urllib.request, uuid
B="http://localhost:8081"
def call(m,p,body=None,tok=None,raw=None,ctype="application/json"):
    data = raw if raw is not None else (None if body is None else json.dumps(body).encode())
    h={"Content-Type":ctype} if data is not None else {}
    if tok: h["Authorization"]="Bearer "+tok
    req=urllib.request.Request(B+p,data=data,headers=h,method=m)
    try:
        with urllib.request.urlopen(req) as r: b=r.read(); return r.status, (json.loads(b) if b[:1] in b'[{' else b[:80])
    except urllib.error.HTTPError as e: return e.code, json.loads(e.read() or b"{}")
def multipart(fields, file=None):
    bd=uuid.uuid4().hex; out=b""
    for k,v in fields.items(): out+=f'--{bd}\r\nContent-Disposition: form-data; name="{k}"\r\n\r\n{v}\r\n'.encode()
    if file: out+=f'--{bd}\r\nContent-Disposition: form-data; name="file"; filename="{file}"\r\nContent-Type: application/pdf\r\n\r\n'.encode()+open(file,'rb').read()+b"\r\n"
    return out+f"--{bd}--\r\n".encode(), "multipart/form-data; boundary="+bd
tok=lambda u,p: call("POST","/api/auth/login",{"username":u,"password":p})[1]["token"]
adm,off,t1=tok("admin","Admin@123"),tok("office","Office@123"),tok("teacher1","Teacher@123")
sa,sa2,sb=tok("s2a01","Student@123"),tok("s2a02","Student@123"),tok("s2b01","Student@123")
me_a=call("GET","/api/me",tok=sa)[1]; me_b=call("GET","/api/me",tok=sb)[1]
ex=call("GET","/api/student/exams",tok=sa)[1]; active_a=[e for e in ex if e["canScan"]][0]["session"]["id"]
code=call("GET",f"/api/sessions/{active_a}",tok=t1)[1]["session"]["checkInCode"]
exb=call("GET","/api/student/exams",tok=sb)[1]; active_b=[e for e in exb if e["canScan"]][0]["session"]["id"]
code_b=call("GET",f"/api/sessions/{active_b}",tok=t1)[1]["session"]["checkInCode"]
att=call("POST","/api/student/scan",{"sessionId":active_a,"cardUid":me_a["cardUid"],"checkInCode":code},sa)[1]["id"]
print("B on time:", call("POST","/api/student/scan",{"sessionId":active_b,"cardUid":me_b["cardUid"],"checkInCode":code_b},sb)[1]["attendanceStatus"])
body,ct=multipart({"attendanceId":att,"explanation":"Bus broke down near the market, had to walk."},"letter.pdf"); r=call("POST","/api/student/late-requests",raw=body,tok=sa,ctype=ct); print("submit:", r[0], r[1].get("status"), "docs", len(r[1].get("documents",[]))); rid=r[1]["id"]; doc=r[1]["documents"][0]["id"]
print("other student reads doc:", call("GET",f"/api/documents/{doc}",tok=sa2)[0], "| office reads doc:", call("GET",f"/api/documents/{doc}",tok=off)[0])
print("teacher approve (rule off):", call("POST",f"/api/late-requests/{rid}/decision",{"decision":"APPROVED"},t1)[1]["code"])
print("office reject without reason:", call("POST",f"/api/late-requests/{rid}/decision",{"decision":"REJECTED"},off)[1]["code"])
r=call("POST",f"/api/late-requests/{rid}/decision",{"decision":"APPROVED","comment":"Confirmed with bus company"},off); print("office approve:", r[0], r[1]["status"], "| attendance still", r[1]["attendanceStatus"], "| scan time kept", r[1]["scannedAt"], [h["action"] for h in r[1]["history"]])
print("student notified:", call("GET","/api/notifications",tok=sa)[1]["items"][0]["title"])
print("teacher sees decision:", [(x["studentName"],x["status"],x["reviewerName"]) for x in call("GET","/api/late-requests",tok=t1)[1]][:1])
print("office pending:", len(call("GET","/api/late-requests?status=PENDING",tok=off)[1]), "| search 'vanna':", len(call("GET","/api/late-requests?q=vanna",tok=off)[1]))
print("close B -> absent count:", call("POST",f"/api/admin/sessions/{active_b}/close",tok=adm)[1]["absent"])
rep=call("GET",f"/api/reports/attendance?sessionId={active_a}",tok=t1)[1]; print("report rows:", len(rep), rep[0]["studentName"], rep[0]["attendanceStatus"], rep[0]["lateRequestStatus"])
print("csv:", call("GET","/api/reports/attendance.csv?lateOnly=true",tok=off)[1][:70])
print("office stats:", {k:v for k,v in call("GET","/api/office/stats",tok=off)[1].items() if k!="recentPending"})
print("admin stats:", call("GET","/api/admin/stats",tok=adm)[1])
print("audit:", [a["action"] for a in call("GET","/api/admin/audit-logs?size=8",tok=adm)[1]["items"]])
