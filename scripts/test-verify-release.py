#!/usr/bin/env python3
"""Exercise release-verification rejection paths without private keys or Android tooling."""
import hashlib,pathlib,subprocess,sys,tempfile,unittest
SCRIPT=pathlib.Path(__file__).with_name("verify-release.py").resolve()
class ReleaseVerificationTest(unittest.TestCase):
    def run_check(self,change=None):
        with tempfile.TemporaryDirectory() as folder:
            p=pathlib.Path(folder);(p/"release-report").mkdir();(p/"app").mkdir()
            (p/"app/build.gradle.kts").write_text("versionCode = 47")
            cert=b"public-test-certificate";(p/"cert.der").write_bytes(cert);digest=hashlib.sha256(cert).hexdigest()
            for path in ["app/build/outputs/apk/release/app-release.apk","app/build/outputs/bundle/release/app-release.aab"]:
                f=p/path;f.parent.mkdir(parents=True,exist_ok=True);f.write_bytes(b"artifact")
            r=p/"release-report"
            (r/"permissions.txt").write_text("uses-permission: android.permission.INTERNET")
            (r/"apk-badging.txt").write_text("package: name='com.mawja.player' versionCode='47' versionName='1.0.0'")
            (r/"apk-signature.txt").write_text("Signer #1 certificate SHA-256 digest: "+digest)
            (r/"bundle-certificate.txt").write_text("SHA256: "+":".join(digest[i:i+2] for i in range(0,len(digest),2)))
            (r/"bundle-signature.txt").write_text("jar verified.")
            (r/"bundle-manifest.xml").write_text('<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.mawja.player" android:versionCode="47"><uses-permission android:name="android.permission.INTERNET"/><application android:debuggable="false" android:allowBackup="false" android:usesCleartextTraffic="false"><meta-data android:name="com.google.android.gms.car.application" android:resource="@xml/automotive_app_desc"/><service android:name=".playback.PlaybackService" android:exported="true"><intent-filter><action android:name="android.media.browse.MediaBrowserService"/></intent-filter></service></application></manifest>')
            if change:change(r)
            result=subprocess.run([sys.executable,str(SCRIPT),str(p/"cert.der")],cwd=p,capture_output=True,text=True)
            return result.returncode
    def test_accepts_matching_release(self):self.assertEqual(0,self.run_check())
    def test_rejects_unprotected_export(self):
        self.assertNotEqual(0,self.run_check(lambda r:(r/"bundle-manifest.xml").write_text((r/"bundle-manifest.xml").read_text().replace("</application>", '<receiver android:name="unexpected.Receiver" android:exported="true"/></application>'))))
    def test_rejects_backup(self):
        self.assertNotEqual(0,self.run_check(lambda r:(r/"bundle-manifest.xml").write_text((r/"bundle-manifest.xml").read_text().replace('allowBackup="false"','allowBackup="true"'))))
    def test_rejects_unexpected_permission(self):
        self.assertNotEqual(0,self.run_check(lambda r:(r/"bundle-manifest.xml").write_text((r/"bundle-manifest.xml").read_text().replace("<application", '<uses-permission android:name="android.permission.RECORD_AUDIO"/><application'))))
    def test_rejects_precise_location_in_apk(self):
        self.assertNotEqual(0,self.run_check(lambda r:(r/"permissions.txt").write_text((r/"permissions.txt").read_text()+"\nuses-permission: android.permission.ACCESS_FINE_LOCATION")))
    def test_rejects_precise_location_in_bundle(self):
        self.assertNotEqual(0,self.run_check(lambda r:(r/"bundle-manifest.xml").write_text((r/"bundle-manifest.xml").read_text().replace("<application", '<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION"/><application'))))
    def test_rejects_incomplete_permission_dump(self):
        self.assertNotEqual(0,self.run_check(lambda r:(r/"bundle-manifest.xml").write_text((r/"bundle-manifest.xml").read_text().replace("android.permission.INTERNET","removed.permission"))))
    def test_rejects_background_and_approximate_location_in_both_outputs(self):
        for permission in ("ACCESS_BACKGROUND_LOCATION", "ACCESS_COARSE_LOCATION"):
            def add_to_apk(report):
                path = report / "permissions.txt"
                path.write_text(path.read_text() + "\nuses-permission: android.permission." + permission)
            def add_to_bundle(report):
                path = report / "bundle-manifest.xml"
                path.write_text(path.read_text().replace("<application", f'<uses-permission-sdk-23 android:name="android.permission.{permission}"/><application'))
            self.assertNotEqual(0, self.run_check(add_to_apk))
            self.assertNotEqual(0, self.run_check(add_to_bundle))

    def test_accepts_modern_v2_signer(self):
        def modern(r):
            p=r/"apk-signature.txt"
            p.write_text(p.read_text().replace("Signer #1 certificate","V2 Signer: certificate"))
        self.assertEqual(0,self.run_check(modern))
    def test_rejects_additional_mismatched_signer(self):
        self.assertNotEqual(0,self.run_check(lambda r:(r/"apk-signature.txt").write_text((r/"apk-signature.txt").read_text()+"\nV3 Signer: certificate SHA-256 digest: "+"0"*64)))
    def test_rejects_wrong_apk_signer(self):self.assertNotEqual(0,self.run_check(lambda r:(r/"apk-signature.txt").write_text("Signer #1 certificate SHA-256 digest: "+"0"*64)))
    def test_rejects_wrong_bundle_signer(self):self.assertNotEqual(0,self.run_check(lambda r:(r/"bundle-certificate.txt").write_text("SHA256: "+"0"*64)))
    def test_rejects_debug_apk(self):self.assertNotEqual(0,self.run_check(lambda r:(r/"apk-badging.txt").write_text((r/"apk-badging.txt").read_text()+"\napplication-debuggable")))
    def test_rejects_debug_bundle(self):self.assertNotEqual(0,self.run_check(lambda r:(r/"bundle-manifest.xml").write_text((r/"bundle-manifest.xml").read_text().replace('debuggable="false"','debuggable="true"'))))
    def test_rejects_wrong_bundle_version(self):self.assertNotEqual(0,self.run_check(lambda r:(r/"bundle-manifest.xml").write_text((r/"bundle-manifest.xml").read_text().replace('versionCode="47"','versionCode="46"'))))
    def test_rejects_optional_automotive_conflict(self):
        self.assertNotEqual(0,self.run_check(lambda r:(r/"bundle-manifest.xml").write_text((r/"bundle-manifest.xml").read_text().replace("<application",'<uses-feature android:name="android.hardware.type.automotive" android:required="false"/><application'))))
    def test_rejects_required_automotive_conflict(self):
        self.assertNotEqual(0,self.run_check(lambda r:(r/"bundle-manifest.xml").write_text((r/"bundle-manifest.xml").read_text().replace("<application",'<uses-feature android:name="android.hardware.type.automotive" android:required="true"/><application'))))
    def test_rejects_automotive_in_apk(self):
        self.assertNotEqual(0,self.run_check(lambda r:(r/"apk-badging.txt").write_text((r/"apk-badging.txt").read_text()+"\nuses-feature-not-required: name='android.hardware.type.automotive'")))
    def test_rejects_missing_android_auto_metadata(self):
        self.assertNotEqual(0,self.run_check(lambda r:(r/"bundle-manifest.xml").write_text((r/"bundle-manifest.xml").read_text().replace("com.google.android.gms.car.application","removed.car.application"))))
    def test_rejects_missing_media_browser(self):
        self.assertNotEqual(0,self.run_check(lambda r:(r/"bundle-manifest.xml").write_text((r/"bundle-manifest.xml").read_text().replace("android.media.browse.MediaBrowserService","removed.MediaBrowserService"))))
if __name__=="__main__":unittest.main()
