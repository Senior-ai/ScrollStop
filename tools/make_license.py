#!/usr/bin/env python3
"""Issue a ScrollStop Premium licence key.

Usage:
  python3 tools/make_license.py --key scrollstop-license-private.pem --name "Shon" --plan lifetime
  python3 tools/make_license.py --key scrollstop-license-private.pem --name "Dana" --plan monthly --days 31

The private key must never be committed. Requires: pip install cryptography
"""
import argparse
import base64
import time

from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec


def b64(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).decode().rstrip("=")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--key", required=True, help="PEM private key (P-256)")
    parser.add_argument("--name", required=True, help="who the licence is for")
    parser.add_argument("--plan", default="monthly", help="label shown in the app, e.g. monthly or lifetime")
    parser.add_argument("--days", type=int, default=0, help="days until it expires; 0 = never")
    args = parser.parse_args()
    if "|" in args.name or "|" in args.plan:
        parser.error("name and plan can't contain |")

    with open(args.key, "rb") as f:
        key = serialization.load_pem_private_key(f.read(), password=None)
    expires = int(time.time()) + args.days * 86400 if args.days else 0
    payload = f"{args.name}|{args.plan}|{expires}".encode()
    signature = key.sign(payload, ec.ECDSA(hashes.SHA256()))
    print(f"SS1.{b64(payload)}.{b64(signature)}")


if __name__ == "__main__":
    main()
