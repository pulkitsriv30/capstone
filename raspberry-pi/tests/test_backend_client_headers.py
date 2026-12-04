import sys
import tempfile
import unittest
from pathlib import Path

# Pi modules are imported relative to the raspberry-pi folder (see main.py).
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from services.backend_client import BackendClient  # noqa: E402


ENCODED_TEXT = "Your%20keys%20are%20on%20the%20caf%C3%A9%20table%20%E2%80%94%202%2B%20steps"
DECODED_TEXT = "Your keys are on the café table — 2+ steps"


class FakeResponse:
    def __init__(self, headers, content=b""):
        self.headers = headers
        self.content = content

    def raise_for_status(self):
        pass


class FakeSession:
    def __init__(self, response):
        self.response = response

    def post(self, url, **kwargs):
        return self.response


class DescribeEnvironmentHeaderTest(unittest.TestCase):
    def describe_with_headers(self, headers):
        client = BackendClient("http://backend.invalid")
        client.session = FakeSession(FakeResponse(headers, content=b"mp3-bytes"))
        with tempfile.TemporaryDirectory() as temp_dir:
            image_path = Path(temp_dir) / "camera.jpg"
            image_path.write_bytes(b"jpeg")
            return client.describe_environment(image_path)

    def test_response_text_header_is_url_decoded(self):
        result = self.describe_with_headers({
            "Content-Type": "audio/mpeg",
            "X-Response-Text": ENCODED_TEXT,
            "X-Navigation-Status": "environment_described",
        })
        self.assertEqual(result["text"], DECODED_TEXT)
        self.assertEqual(result["audio"], b"mp3-bytes")

    def test_missing_response_text_header_stays_empty(self):
        result = self.describe_with_headers({"Content-Type": "audio/mpeg"})
        self.assertEqual(result["text"], "")


if __name__ == "__main__":
    unittest.main()
