"""
Foodie Order Monitor

An independent REST client that authenticates with Foodie using
client credentials and retrieves orders belonging to a customer.

The client obtains a JWT before accessing protected endpoints.
It can also simulate an invalid token to demonstrate HTTP 401 handling.
"""

import argparse
import getpass
import json
import os

from urllib.request import Request, urlopen
from urllib.error import HTTPError, URLError


# Base address of the Foodie application.
# Override this address to route requests through the local Nginx proxy.
BASE_URL = os.environ.get("FOODIE_BASE_URL", "http://localhost:8080").rstrip("/")


def call_api(path, data=None, token=None):
    """
    Sends an HTTP request to the Foodie REST API.

    When data is provided, the request uses POST with a JSON body.
    Without data, the request uses GET.

    A bearer token is included when accessing protected endpoints.

    Args:
        path: API endpoint path.
        data: Optional dictionary to send as JSON.
        token: Optional JWT access token.

    Returns:
        The decoded JSON response.

    Raises:
        HTTPError: If Foodie returns an HTTP error.
        URLError: If the server cannot be reached.
    """

    # Tell Foodie that the request body contains JSON.
    headers = {"Content-Type": "application/json"}

    # Protected endpoints require the JWT in the Authorization header.
    # The token is sent using the Bearer authentication scheme.
    if token:
        headers["Authorization"] = f"Bearer {token}"

    # Convert the Python dictionary into JSON and encode it as bytes.
    # GET requests have no request body.
    body = json.dumps(data).encode("utf-8") if data is not None else None

    # Build the HTTP request.
    # urllib automatically selects POST when data is provided.
    request = Request(
        BASE_URL + path,
        data=body,
        headers=headers
    )

    # Limit the time spent waiting for the HTTP operation.
    # The context manager closes the response after reading it.
    with urlopen(request, timeout=5) as response:

        # Decode the JSON response into a Python dictionary or list.
        return json.load(response)


def main():
    """
    Runs the order monitoring workflow.

    The client authenticates with Foodie, retrieves the JWT,
    and requests the orders of the selected customer.
    """

    # Configure the command-line arguments.
    parser = argparse.ArgumentParser()

    # The customer ID determines which orders will be retrieved.
    parser.add_argument(
        "--customer-id",
        type=int,
        required=True
    )

    # This optional flag replaces the valid JWT with an invalid value.
    # It allows the user to demonstrate authentication failure.
    parser.add_argument(
        "--invalid-token",
        action="store_true"
    )

    # Read the arguments provided when starting the program.
    args = parser.parse_args()

    # Read the client identifier from the terminal.
    client_id = input("Client ID: ")

    # Read the secret without displaying it in the terminal.
    # Credentials are entered at runtime and are not stored in this file.
    secret = getpass.getpass("Client secret: ")

    try:
        # Request a JWT from the Foodie authentication endpoint.
        # Foodie verifies the client credentials and returns an access token.
        auth = call_api(
            "/api/v1/auth/client-tokens",
            {
                "clientId": client_id,
                "clientSecret": secret
            }
        )

        print("Authentication successful")

        # Use the JWT returned by Foodie.
        # When testing an invalid token, send a deliberately invalid value.
        token = (
            "invalid-token"
            if args.invalid_token
            else auth["accessToken"]
        )

        # Retrieve the orders of the specified customer.
        # The JWT must contain the required API permissions.
        orders = call_api(
            f"/api/v1/orders/customer/{args.customer_id}",
            token=token
        )

        # Display the returned orders in readable JSON format.
        # An empty list means no orders were returned for this customer.
        print(json.dumps(orders, indent=2, ensure_ascii=False))

    except HTTPError as error:
        # Handle responses such as 401 Unauthorized or 403 Forbidden.
        print(f"HTTP {error.code}: {error.reason}")
        return 1

    except (URLError, TimeoutError) as error:
        # Handle connection problems, such as Foodie being unavailable.
        print(f"Connection failed: {getattr(error, 'reason', error)}")
        return 1

    return 0


# Run main() only when this file is executed directly.
# Importing call_api from another Python file will not start the CLI.
if __name__ == "__main__":
    raise SystemExit(main())
