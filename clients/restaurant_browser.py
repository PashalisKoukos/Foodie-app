"""
Foodie Restaurant Browser

An independent REST client that retrieves open restaurants from Foodie.

After authentication, the user selects a restaurant and views its
available menu items. All restaurant and menu data comes from the
Foodie REST API.
"""

import getpass
from urllib.error import HTTPError, URLError

# Reuse the HTTP helper from the order monitoring client.
# Importing this function does not execute order_monitor.main().
from order_monitor import call_api


def main():
    """
    Runs the restaurant browsing workflow.

    The client authenticates, retrieves restaurants, displays open
    restaurants, and requests the menu of the selected restaurant.
    """

    # Ask for the API client identifier.
    client_id = input("Client ID: ")

    # Hide the secret while it is entered.
    # The secret is sent to Foodie only for authentication.
    secret = getpass.getpass("Client secret: ")

    try:
        # Request a JWT using the Foodie client authentication endpoint.
        # The request is sent as a JSON POST.
        auth = call_api(
            "/api/v1/auth/client-tokens",
            {
                "clientId": client_id,
                "clientSecret": secret
            }
        )

        # Store the access token for subsequent protected requests.
        token = auth["accessToken"]

        print("\nAuthentication successful")

        # Retrieve all restaurants from the Foodie REST API.
        # The Authorization header contains the JWT.
        restaurants = call_api(
            "/api/v1/restaurants",
            token=token
        )

        # Keep only restaurants whose current status is open.
        # The API returns both open and closed restaurants.
        open_restaurants = [
            restaurant
            for restaurant in restaurants
            if restaurant["isOpen"]
        ]

        # Stop the workflow when no restaurants are currently open.
        # This avoids asking the user to select an unavailable restaurant.
        if not open_restaurants:
            print("No open restaurants available.")
            return

        print("\nAvailable restaurants")

        # Display the ID and basic information of each open restaurant.
        # The ID is later used to retrieve the restaurant's menu.
        for restaurant in open_restaurants:
            print(
                f'{restaurant["id"]} - '
                f'{restaurant["name"]} | '
                f'{restaurant["cuisine"]} | '
                f'{restaurant["region"]}'
            )

        # Convert the user's selection into an integer restaurant ID.
        try:
            restaurant_id = int(input("\nSelect restaurant ID: "))
        except ValueError:
            print("Please enter a valid numeric ID.")
            return 1

        # Verify that the selected ID belongs to an open restaurant.
        # The set contains the IDs displayed in the previous step.
        if restaurant_id not in {
            restaurant["id"]
            for restaurant in open_restaurants
        }:
            print("Invalid restaurant selection.")
            return 1

        # Request the selected restaurant's menu.
        # The restaurant ID is included in the API URL.
        items = call_api(
            f"/api/v1/restaurants/{restaurant_id}/items",
            token=token
        )

        print("\nRestaurant menu")

        # Display only menu items marked as available.
        # Each item includes its name and current price.
        available_items = [item for item in items if item["available"]]
        if not available_items:
            print("No available menu items.")
        for item in available_items:
            print(
                f'{item["name"]} - '
                f'{item["price"]} EUR'
            )

    except HTTPError as error:
        # Handle HTTP errors returned by Foodie.
        # 401 indicates missing or invalid authentication.
        # 403 indicates that the authenticated client lacks permission.
        print(f"HTTP {error.code}: {error.reason}")
        return 1

    except (URLError, TimeoutError):
        # Handle unavailable servers and requests that exceed the timeout.
        print(
            "Foodie is unavailable or the request timed out."
        )
        return 1

    return 0


# Start the restaurant browser when the script is run directly.
if __name__ == "__main__":
    raise SystemExit(main())