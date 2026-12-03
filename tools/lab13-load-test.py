#!/usr/bin/env python3
"""Small persistent HTTP/1.1 load runner for the Lab 13 measurements."""

import argparse
import asyncio
import json
import math
import time
from urllib.parse import urlsplit


class Client:
    def __init__(self, reader, writer, host_header, path):
        self.reader = reader
        self.writer = writer
        self.host_header = host_header
        self.path = path

    async def request(self):
        started = time.perf_counter()
        self.writer.write(
            f"GET {self.path} HTTP/1.1\r\nHost: {self.host_header}\r\n"
            "Connection: keep-alive\r\nAccept: */*\r\n\r\n".encode()
        )
        await self.writer.drain()
        status_line = await self.reader.readline()
        if not status_line:
            raise ConnectionError("server closed the connection")
        status = int(status_line.split()[1])
        headers = {}
        while True:
            line = await self.reader.readline()
            if line in (b"\r\n", b"\n", b""):
                break
            key, value = line.decode("iso-8859-1").split(":", 1)
            headers[key.strip().lower()] = value.strip()
        if status != 200:
            raise RuntimeError(f"HTTP {status}")
        if "content-length" in headers:
            await self.reader.readexactly(int(headers["content-length"]))
        elif headers.get("transfer-encoding", "").lower() == "chunked":
            while True:
                size = int((await self.reader.readline()).split(b";", 1)[0].strip(), 16)
                if size == 0:
                    await self.reader.readline()
                    break
                await self.reader.readexactly(size + 2)
        else:
            raise RuntimeError("response has no supported body framing")
        return (time.perf_counter() - started) * 1000

    async def close(self):
        self.writer.close()
        await self.writer.wait_closed()


async def open_client(host, port, use_ssl, host_header, path):
    reader, writer = await asyncio.open_connection(host, port, ssl=use_ssl)
    return Client(reader, writer, host_header, path)


async def main(args):
    parsed = urlsplit(args.url)
    if parsed.scheme not in ("http", "https") or not parsed.hostname:
        raise SystemExit("--url must be an http:// or https:// URL")
    host = parsed.hostname
    port = parsed.port or (443 if parsed.scheme == "https" else 80)
    host_header = parsed.netloc
    path = parsed.path or "/"
    if parsed.query:
        path += "?" + parsed.query
    clients = await asyncio.gather(*(
        open_client(host, port, parsed.scheme == "https", host_header, path)
        for _ in range(args.concurrency)
    ))
    # Let the server accept every idle keep-alive socket before sending the first request.
    await asyncio.sleep(0.25)

    async def run_batch(total, workers, collect=False):
        latencies = []
        errors = []

        async def worker(client, count):
            for _ in range(count):
                try:
                    latency = await client.request()
                    if collect:
                        latencies.append(latency)
                except Exception as error:  # Include transport and non-200 responses.
                    errors.append(type(error).__name__ + ": " + str(error))

        base, remainder = divmod(total, workers)
        await asyncio.gather(*(
            worker(clients[index], base + (index < remainder))
            for index in range(workers)
        ))
        return latencies, errors

    _, warm_errors = await run_batch(
        args.warmup_requests, args.warmup_concurrency
    )
    started = time.perf_counter()
    latencies, errors = await run_batch(args.requests, args.concurrency, collect=True)
    elapsed = time.perf_counter() - started
    await asyncio.gather(*(client.close() for client in clients), return_exceptions=True)

    if warm_errors:
        print(json.dumps({"phase": "warmup", "errors": len(warm_errors), "examples": warm_errors[:3]}))
        raise SystemExit(1)
    ordered = sorted(latencies)

    def percentile(percent):
        if not ordered:
            return None
        return round(ordered[max(0, math.ceil(percent * len(ordered)) - 1)], 2)

    result = {
        "url": args.url,
        "warmup": {"requests": args.warmup_requests, "concurrency": args.warmup_concurrency},
        "measurement": {
            "requests": args.requests,
            "concurrency": args.concurrency,
            "completed": len(latencies),
            "errors": len(errors),
            "durationSeconds": round(elapsed, 3),
            "requestsPerSecond": round(len(latencies) / elapsed, 2),
            "p50Ms": percentile(0.50),
            "p99Ms": percentile(0.99),
            "errorExamples": errors[:3],
        },
    }
    print(json.dumps(result, indent=2))
    if errors:
        raise SystemExit(1)


def parse_args():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--url", required=True)
    parser.add_argument("--warmup-requests", type=int, default=500)
    parser.add_argument("--warmup-concurrency", type=int, default=50)
    parser.add_argument("--requests", type=int, default=2000)
    parser.add_argument("--concurrency", type=int, default=200)
    return parser.parse_args()


if __name__ == "__main__":
    asyncio.run(main(parse_args()))
