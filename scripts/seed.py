import json
import os
import urllib.request

base = os.environ.get("API_URL", "http://localhost:8080")
token = os.environ["ADMIN_TOKEN"]
books = [
    {"title": "The Clockwork Orchard", "author": "Mira Vale", "publicationYear": 2022},
    {"title": "The Clockwork Orchrd", "author": "Mira Vale", "publicationYear": 2022},
    {"title": "Maps of the Quiet Sea", "author": "Rowan Finch", "publicationYear": 2021},
    {"title": "Maps of the Quiet Sea!", "author": "Rowan Finch", "publicationYear": 2021},
    {"title": "A Pocket Guide to Cloud Gardens", "author": "Tessa Brook", "publicationYear": 2023},
]
for book in books:
    request = urllib.request.Request(base + "/api/books", data=json.dumps(book).encode(),
        headers={"Authorization": "Bearer " + token, "Content-Type": "application/json"})
    with urllib.request.urlopen(request) as response:
        print(response.read().decode())
