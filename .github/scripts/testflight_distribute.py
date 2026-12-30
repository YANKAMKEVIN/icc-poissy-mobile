"""Attend qu'Apple ait traité le build envoyé, puis le donne au groupe de testeurs externes.

Utilise la clé API App Store Connect des secrets (ASC_KEY_ID, ASC_ISSUER_ID, ASC_KEY_PATH).
"""
import json
import os
import sys
import time
import unicodedata
import urllib.error
import urllib.parse
import urllib.request

import jwt

API = "https://api.appstoreconnect.apple.com"


def call(method, path, body=None):
    now = int(time.time())
    with open(os.environ["ASC_KEY_PATH"]) as key_file:
        token = jwt.encode(
            {"iss": os.environ["ASC_ISSUER_ID"], "iat": now, "exp": now + 600, "aud": "appstoreconnect-v1"},
            key_file.read(),
            algorithm="ES256",
            headers={"kid": os.environ["ASC_KEY_ID"]},
        )
    request = urllib.request.Request(
        API + path,
        method=method,
        data=json.dumps(body).encode() if body else None,
        headers={"Authorization": f"Bearer {token}", "Content-Type": "application/json"},
    )
    try:
        with urllib.request.urlopen(request, timeout=60) as response:
            text = response.read()
            return response.status, json.loads(text) if text else {}
    except urllib.error.HTTPError as error:
        return error.code, {"detail": error.read().decode(errors="replace")[:1500]}
    except (urllib.error.URLError, TimeoutError) as error:
        return 0, {"detail": str(error)}


def get(path, **params):
    query = urllib.parse.urlencode(params)
    status, data = call("GET", f"{path}?{query}")
    if status != 200:
        raise RuntimeError(f"GET {path} : {status} {data.get('detail')}")
    return data["data"]


def wait_for_build(app_id, number, timeout=2700, pause=60):
    deadline = time.time() + timeout
    while True:
        try:
            builds = get("/v1/builds", **{"filter[app]": app_id, "filter[version]": number})
        except RuntimeError as error:
            # Une panne passagère ne doit pas faire perdre le build ; un refus de la clé, si.
            if " 401 " in str(error) or " 403 " in str(error):
                raise
            print(error, flush=True)
            builds = []
        state = builds[0]["attributes"]["processingState"] if builds else "absent"
        print(f"Build {number} : {state}", flush=True)
        if state == "VALID":
            return builds[0]["id"]
        if state in ("FAILED", "INVALID"):
            raise RuntimeError(f"Apple a refusé le build {number} ({state}).")
        if time.time() >= deadline:
            raise RuntimeError(f"Le build {number} n'est toujours pas traité après {timeout // 60} minutes.")
        time.sleep(pause)


def main():
    bundle_id = os.environ["BUNDLE_ID"]
    group_name = os.environ["TESTFLIGHT_GROUP"]
    number = os.environ["BUILD_NUMBER"]

    apps = [a for a in get("/v1/apps", **{"filter[bundleId]": bundle_id}) if a["attributes"]["bundleId"] == bundle_id]
    if not apps:
        raise RuntimeError(f"Aucune fiche {bundle_id} dans App Store Connect.")
    app_id = apps[0]["id"]

    def normal(name):
        return unicodedata.normalize("NFC", name)

    groups = [
        g for g in get("/v1/betaGroups", **{"filter[app]": app_id, "limit": 50})
        if normal(g["attributes"]["name"]) == normal(group_name) and not g["attributes"]["isInternalGroup"]
    ]
    if not groups:
        raise RuntimeError(f"Groupe externe « {group_name} » introuvable.")

    build_id = wait_for_build(app_id, number)

    status, data = call("POST", f"/v1/betaGroups/{groups[0]['id']}/relationships/builds",
                        {"data": [{"type": "builds", "id": build_id}]})
    if status != 204:
        print(f"::warning::Build non ajouté au groupe « {group_name} » : {status} {data.get('detail')}")
        return

    status, data = call("POST", "/v1/betaAppReviewSubmissions", {"data": {
        "type": "betaAppReviewSubmissions",
        "relationships": {"build": {"data": {"type": "builds", "id": build_id}}},
    }})
    if status == 201:
        print(f"Build {number} ajouté à « {group_name} » et envoyé en validation Apple.")
    else:
        print(f"::warning::Build {number} ajouté à « {group_name} », mais pas envoyé en validation "
              f"(déjà validé, ou fiche « Test Information » incomplète) : {status} {data.get('detail')}")


if __name__ == "__main__":
    try:
        main()
    except RuntimeError as error:
        sys.exit(f"::error::{error}")
