import argparse
import base64
import hashlib
import hmac
import json
import os
import time

parser = argparse.ArgumentParser(description="Create a local development JWT (valid for one hour).")
parser.add_argument("subject")
parser.add_argument("--scope", default="review", choices=["review", "catalog", "admin", "catalog review admin"])
args = parser.parse_args()
secret = os.environ.get("JWT_SECRET", "").encode()
if len(secret) < 32:
    parser.error("Export JWT_SECRET with at least 32 bytes first")
if not args.subject.strip():
    parser.error("Subject must not be blank")

def encode(value):
    return base64.urlsafe_b64encode(value).rstrip(b"=")

now = int(time.time())
header = encode(json.dumps({"alg": "HS256", "typ": "JWT"}).encode())
claims = encode(json.dumps({"iss": "book-resolver-local", "aud": "book-resolver",
    "sub": args.subject, "iat": now, "exp": now + 3600, "scope": args.scope}).encode())
message = header + b"." + claims
print((message + b"." + encode(hmac.new(secret, message, hashlib.sha256).digest())).decode())
