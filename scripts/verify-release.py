#!/usr/bin/env python3
"""Validate public release metadata and matching APK/AAB signing certificates."""
import hashlib,json,pathlib,re,sys,xml.etree.ElementTree as ET
folder=pathlib.Path("release-report")
apk=pathlib.Path("app/build/outputs/apk/release/app-release.apk")
aab=pathlib.Path("app/build/outputs/bundle/release/app-release.aab")
expected_code=int(re.search(r"versionCode\s*=\s*(\d+)",pathlib.Path("app/build.gradle.kts").read_text())[1])
expected_cert=hashlib.sha256(pathlib.Path(sys.argv[1]).read_bytes()).hexdigest()
badging=(folder/"apk-badging.txt").read_text()
m=re.search(r"package: name='([^']+)' versionCode='([^']+)' versionName='([^']+)'",badging)
assert m and m[1]=="com.mawja.player" and int(m[2])==expected_code,"Wrong package/version"
assert "application-debuggable" not in badging,"APK is debuggable"
apk_info=(folder/"apk-signature.txt").read_text()
apk_certs=re.findall(r"(?:Signer #\d+|V[23](?:\.\d+)? Signer):? certificate SHA-256 digest: ([0-9a-fA-F]+)",apk_info)
assert apk_certs,"Unrecognized apksigner certificate output"
assert {value.lower() for value in apk_certs}=={expected_cert},"APK signer mismatch"
bundle_info=(folder/"bundle-certificate.txt").read_text()
bundle_cert=re.search(r"SHA256:\s*([0-9A-Fa-f:]+)",bundle_info)
assert bundle_cert and bundle_cert[1].replace(":","").lower()==expected_cert,"AAB signer mismatch"
assert "jar verified" in (folder/"bundle-signature.txt").read_text(),"AAB signature failed"
manifest=ET.parse(folder/"bundle-manifest.xml").getroot()
android="{http://schemas.android.com/apk/res/android}"
assert manifest.get("package")==m[1] and int(manifest.get(android+"versionCode"))==expected_code,"Bundle package/version mismatch"
# Region selection needs approximate location only, including in merged artifacts.
apk_permissions=(folder/"permissions.txt").read_text()
assert "android.permission.ACCESS_FINE_LOCATION" not in apk_permissions,"APK declares unnecessary precise location"
bundle_permissions={node.get(android+"name") for node in manifest.findall("uses-permission")}
assert "android.permission.ACCESS_FINE_LOCATION" not in bundle_permissions,"Bundle declares unnecessary precise location"
allowed_permissions={"android.permission."+name for name in (
    "INTERNET","WAKE_LOCK","MODIFY_AUDIO_SETTINGS","FOREGROUND_SERVICE",
    "FOREGROUND_SERVICE_MEDIA_PLAYBACK","READ_MEDIA_AUDIO","READ_MEDIA_VIDEO",
    "READ_MEDIA_VISUAL_USER_SELECTED","ACCESS_COARSE_LOCATION","READ_EXTERNAL_STORAGE","ACCESS_NETWORK_STATE")}
allowed_permissions.add("com.mawja.player.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
assert not bundle_permissions-allowed_permissions,"Unexpected production permissions: "+str(bundle_permissions-allowed_permissions)
assert "android.permission.ACCESS_COARSE_LOCATION" in apk_permissions and "android.permission.ACCESS_COARSE_LOCATION" in bundle_permissions,"Approximate location permission missing"
application=manifest.find("application")
assert application is not None and application.get(android+"debuggable","false")=="false","Bundle is debuggable"
assert application.get(android+"allowBackup")=="false","Production backup must remain disabled"
assert application.get(android+"usesCleartextTraffic")=="false","Broad cleartext traffic enabled"
public_components={"com.mawja.player.MainActivity","com.mawja.player.playback.PlaybackService","androidx.media3.session.MediaButtonReceiver"}
protected_components={"androidx.profileinstaller.ProfileInstallReceiver":"android.permission.DUMP","androidx.media3.session.BluetoothValidationActivity":"android.permission.BLUETOOTH_PRIVILEGED"}
for node in application:
    if node.tag not in {"activity","activity-alias","service","receiver","provider"} or node.get(android+"exported")!="true": continue
    name=node.get(android+"name","")
    if name.startswith("."): name="com.mawja.player"+name
    assert name in public_components or (name in protected_components and node.get(android+"permission")==protected_components[name]),"Unexpected exported component: "+name
# This is the phone/Android Auto bundle. Automotive OS requires its own manifest.
assert "android.hardware.type.automotive" not in badging,"Phone APK declares Automotive OS hardware"
assert not any(node.get(android+"name")=="android.hardware.type.automotive" for node in manifest.findall("uses-feature")),"Phone bundle declares Automotive OS hardware, even when required=false"
auto_metadata=[node for node in application.findall("meta-data") if node.get(android+"name")=="com.google.android.gms.car.application"]
assert len(auto_metadata)==1 and auto_metadata[0].get(android+"resource"),"Android Auto metadata missing"
services=application.findall("service")
assert any(node.get(android+"exported")=="true" and any(action.get(android+"name")=="android.media.browse.MediaBrowserService" for action in node.findall("intent-filter/action")) for node in services),"Exported Android Auto media browser service missing"
def info(p):
    return {"file":p.name,"bytes":p.stat().st_size,"sha256":hashlib.sha256(p.read_bytes()).hexdigest()}
result={"applicationId":m[1],"versionCode":int(m[2]),"versionName":m[3],
        "debuggable":False,"certificateSha256":expected_cert,
        "approximateLocationOnly":True,
        "androidAutoDeclared":True,"automotiveHardwareDeclared":False,
        "apk":info(apk),"aab":info(aab),"apkAndBundleCertificateMatch":True}
(folder/"release-verification.json").write_text(json.dumps(result,indent=2)+"\n")
print(json.dumps(result,indent=2))
