
const API = "/api";

let token = localStorage.getItem("token");
let currentUser = null;
let currentRole = null;
let allEvents = [];

const $ = (id) => document.getElementById(id);

function escapeHTML(value) {
    return String(value ?? "").replace(/[&<>"']/g, (char) => ({
        "&": "&amp;",
        "<": "&lt;",
        ">": "&gt;",
        '"': "&quot;",
        "'": "&#39;"
    })[char]);
}

// API requests
async function apiRequest(url, options = {}) {
    const headers = {
        "Content-Type": "application/json",
        ...(options.headers || {})
    };

    if (token) {
        headers.Authorization = `Bearer ${token}`;
    }

    const response = await fetch(API + url, {
        ...options,
        headers
    });

    if (response.status === 401) {
        logout();
        throw new Error("Session expired. Please login again.");
    }

    if (response.status === 403) {
        throw new Error("You do not have permission to perform this action.");
    }

    if (response.status === 409) {
        const data = await response.json().catch(() => ({}));
        throw new Error(data.message || "Conflict: This operation cannot be completed.");
    }

    if (!response.ok) {
        const data = await response.json().catch(() => ({}));
        throw new Error(
            data.message || data.error || `Request failed: ${response.status}`
        );
    }

    if (response.status === 204) return null;

    return response.json();
}

function showMessage(elementId, message) {
    $(elementId).textContent = message;
}

// Login and Register tab buttons
$("showLoginBtn").addEventListener("click", () => {
    $("loginForm").hidden = false;
    $("registerForm").hidden = true;
    showMessage("authMessage", "");
});

$("showRegisterBtn").addEventListener("click", () => {
    $("loginForm").hidden = true;
    $("registerForm").hidden = false;
    showMessage("authMessage", "");
});

// Login
$("loginForm").addEventListener("submit", async (event) => {
    event.preventDefault();

    try {
        const result = await apiRequest("/auth/login", {
            method: "POST",
            body: JSON.stringify({
                username: $("loginUsername").value,
                password: $("loginPassword").value
            })
        });

        token = result.token;
        localStorage.setItem("token", token);

        await loadCurrentUser();

    } catch (error) {
        showMessage("authMessage", error.message);
    }
});

// Register
$("registerForm").addEventListener("submit", async (event) => {
    event.preventDefault();

    try {
        const result = await apiRequest("/auth/register", {
            method: "POST",
            body: JSON.stringify({
                username: $("registerUsername").value,
                fullName: $("registerFullName").value,
                password: $("registerPassword").value
            })
        });

        token = result.token;
        localStorage.setItem("token", token);

        await loadCurrentUser();

    } catch (error) {
        showMessage("authMessage", error.message);
    }
});

// Get logged-in user details
async function loadCurrentUser() {
    try {
        currentUser = await apiRequest("/auth/me");
        currentRole = currentUser.role;

        $("authSection").hidden = true;
        $("appSection").hidden = false;

        $("currentUser").textContent =
            currentUser.fullName || currentUser.username;

        $("currentRole").textContent = "Role: " + currentRole;

        // Show event creation only to staff
        $("eventFormContainer").hidden =
            !["ADMIN", "ORGANIZER"].includes(currentRole);

        // Admin section only for ADMIN
        $("adminSection").hidden = currentRole !== "ADMIN";

        await loadEvents();
        await loadReservations();

        if (currentRole === "ADMIN") {
            await loadAdminData();
        }

    } catch (error) {
        showMessage("authMessage", error.message);
    }
}

// Logout
function logout() {
    token = null;
    currentUser = null;
    currentRole = null;

    localStorage.removeItem("token");

    $("authSection").hidden = false;
    $("appSection").hidden = true;
}

// Logout button
$("logoutBtn").addEventListener("click", logout);

// Navigation
document.querySelectorAll(".nav-btn").forEach((button) => {
    button.addEventListener("click", () => {

        document.querySelectorAll("#appSection > .panel").forEach((section) => {
            section.hidden = true;
        });

        $(button.dataset.section).hidden = false;
    });
});

// Load events
async function loadEvents() {
    try {
        allEvents = await apiRequest("/events");
        displayEvents(allEvents);

    } catch (error) {
        showMessage("eventsMessage", error.message);
    }
}

// Display event cards
function displayEvents(events) {
    const container = $("eventsList");
    container.innerHTML = "";

    if (!events.length) {
        container.textContent = "No events found.";
        return;
    }

    events.forEach((event) => {

        const card = document.createElement("div");
        card.className = "card";

        card.innerHTML = `
            <h3>${escapeHTML(event.name)}</h3>

            <p>${escapeHTML(event.description)}</p>

            <p>
                <strong>Venue:</strong>
                ${escapeHTML(event.venue)}
            </p>

            <p>
                <strong>Date:</strong>
                ${escapeHTML(event.eventDate)}
            </p>

            <p>
                <strong>Price:</strong>
                Rs. ${escapeHTML(event.ticketPrice)}
            </p>

            <p>
                <strong>Available Seats:</strong>
                ${escapeHTML(event.availableSeats)}
            </p>

            <p>
                <strong>Organizer:</strong>
                ${escapeHTML(event.organizer)}
            </p>

            ${currentRole === "CUSTOMER" && event.availableSeats > 0
                ? `<button type="button" class="book-btn">Book Tickets</button>`
                : ""}
        `;

        const bookButton = card.querySelector(".book-btn");

        if (bookButton) {
            bookButton.addEventListener("click", () => bookTickets(event));
        }

        container.appendChild(card);
    });
}

// Search events
$("searchEventsBtn").addEventListener("click", () => {

    const keyword = $("eventSearch").value.toLowerCase();

    const filtered = allEvents.filter((event) =>
        event.name.toLowerCase().includes(keyword) ||
        (event.venue || "").toLowerCase().includes(keyword)
    );

    displayEvents(filtered);
});

// Create event
$("eventForm").addEventListener("submit", async (event) => {
    event.preventDefault();

    try {
        const eventData = {
            name: $("eventTitle").value,
            description: $("eventDescription").value,
            venue: $("eventLocation").value,
            eventDate: $("eventDate").value,
            ticketPrice: Number($("eventPrice").value),
            totalSeats: Number($("eventTotalSeats").value)
        };

        await apiRequest("/events", {
            method: "POST",
            body: JSON.stringify(eventData)
        });

        showMessage("eventsMessage", "Event created successfully!");

        $("eventForm").reset();

        await loadEvents();

    } catch (error) {
        showMessage("eventsMessage", error.message);
    }
});

// Book tickets
async function bookTickets(event) {

    const seats = Number(prompt(
        `How many seats do you want to book? (1-${event.availableSeats})`
    ));

    if (!Number.isInteger(seats) || seats < 1) {
        alert("Please enter a valid number of seats.");
        return;
    }

    try {
        await apiRequest("/reservations", {
            method: "POST",
            body: JSON.stringify({
                eventId: event.id,
                seats: seats
            })
        });

        alert("Reservation successful!");

        await loadEvents();
        await loadReservations();

    } catch (error) {
        alert(error.message);
    }
}

// Load reservations
async function loadReservations() {

    try {
        let reservations = [];

        if (currentRole === "CUSTOMER") {

            reservations = await apiRequest("/reservations/my");

        } else if (["ADMIN", "ORGANIZER"].includes(currentRole)) {

            reservations = await apiRequest("/reservations");
        }

        displayReservations(reservations);

    } catch (error) {
        showMessage("reservationsMessage", error.message);
    }
}

// Display reservations
function displayReservations(reservations) {

    const container = $("reservationsList");
    container.innerHTML = "";

    if (!reservations.length) {
        container.textContent = "No reservations found.";
        return;
    }

    reservations.forEach((reservation) => {

        const card = document.createElement("div");
        card.className = "card";

        const canManageReservation =
            reservation.status === "CONFIRMED" &&
            ["CUSTOMER", "ADMIN"].includes(currentRole);

        card.innerHTML = `
            <h3>
                Reservation: ${escapeHTML(reservation.reservationCode)}
            </h3>

            <p>
                <strong>Customer:</strong>
                ${escapeHTML(reservation.customer)}
            </p>

            <p>
                <strong>Event ID:</strong>
                ${escapeHTML(reservation.eventId)}
            </p>

            <p>
                <strong>Seats:</strong>
                ${escapeHTML(reservation.seats)}
            </p>

            <p>
                <strong>Amount:</strong>
                Rs. ${escapeHTML(reservation.amount)}
            </p>

            <p>
                <strong>Status:</strong>
                ${escapeHTML(reservation.status)}
            </p>

            ${canManageReservation
                ? `
                    <button type="button" class="edit-btn">
                        Edit Seats
                    </button>

                    <button type="button" class="cancel-btn">
                        Cancel Reservation
                    </button>
                  `
                : ""}
        `;

        const editButton = card.querySelector(".edit-btn");
        const cancelButton = card.querySelector(".cancel-btn");

        if (editButton) {
            editButton.addEventListener("click", () =>
                updateReservation(reservation.id, reservation.seats)
            );
        }

        if (cancelButton) {
            cancelButton.addEventListener("click", () =>
                cancelReservation(reservation.id)
            );
        }

        container.appendChild(card);
    });
}

// Update reservation seats
async function updateReservation(id, currentSeats) {

    const newSeats = Number(prompt(
        "Enter the new number of seats (1-10):",
        currentSeats
    ));

    if (!Number.isInteger(newSeats) || newSeats < 1 || newSeats > 10) {
        alert("Please enter a valid number of seats between 1 and 10.");
        return;
    }

    if (newSeats === Number(currentSeats)) {
        alert("The number of seats has not changed.");
        return;
    }

    try {

        await apiRequest("/reservations/" + encodeURIComponent(id), {
            method: "PUT",
            body: JSON.stringify({
                seats: newSeats
            })
        });

        alert("Reservation updated successfully!");

        await loadReservations();
        await loadEvents();

    } catch (error) {
        alert(error.message);
    }
}

// Cancel reservation
async function cancelReservation(id) {

    if (!confirm("Are you sure you want to cancel this reservation?")) {
        return;
    }

    try {

        await apiRequest("/reservations/" + encodeURIComponent(id), {
            method: "DELETE"
        });

        alert("Reservation cancelled successfully!");

        await loadReservations();
        await loadEvents();

    } catch (error) {
        alert(error.message);
    }
}

// Admin statistics and users
async function loadAdminData() {

    try {
        const stats = await apiRequest("/admin/stats");

        $("statsContent").innerHTML = `
            <p>Total Users: ${escapeHTML(stats.totalUsers)}</p>
            <p>Total Events: ${escapeHTML(stats.totalEvents)}</p>
            <p>Tickets Sold: ${escapeHTML(stats.ticketsSold)}</p>
            <p>Total Revenue: Rs. ${escapeHTML(stats.totalRevenue)}</p>
        `;

        const users = await apiRequest("/admin/users");

        $("usersList").innerHTML = "";

        users.forEach((user) => {

            const card = document.createElement("div");
            card.className = "card";

            card.innerHTML = `
                <p>
                    <strong>Username:</strong>
                    ${escapeHTML(user.username)}
                </p>

                <p>
                    <strong>Full Name:</strong>
                    ${escapeHTML(user.fullName)}
                </p>

                <p>
                    <strong>Role:</strong>
                    ${escapeHTML(user.role)}
                </p>

                <button type="button" class="admin-edit-btn">
                    Edit User
                </button>

                <button type="button" class="admin-delete-btn">
                    Delete User
                </button>
            `;

            card.querySelector(".admin-edit-btn")
                .addEventListener("click", () => editUser(user));

            card.querySelector(".admin-delete-btn")
                .addEventListener("click", () => deleteUser(user));

            $("usersList").appendChild(card);
        });

    } catch (error) {
        showMessage("eventsMessage", error.message);
    }
}

// Edit user
async function editUser(user) {

    const newFullName = prompt(
        "Enter new Full Name:",
        user.fullName
    );

    if (newFullName === null) {
        return;
    }

    if (!newFullName.trim()) {
        alert("Full Name cannot be empty.");
        return;
    }

    try {
        await apiRequest(
            "/admin/users/" + encodeURIComponent(user.id),
            {
                method: "PUT",
                body: JSON.stringify({
                    fullName: newFullName.trim()
                })
            }
        );

        alert("User updated successfully!");

        await loadAdminData();

    } catch (error) {
        alert(error.message);
    }
}

// Delete user
async function deleteUser(user) {

    const confirmed = confirm(
        "Are you sure you want to delete user: " +
        user.username + "?"
    );

    if (!confirmed) {
        return;
    }

    try {
        await apiRequest(
            "/admin/users/" + encodeURIComponent(user.id),
            {
                method: "DELETE"
            }
        );

        alert("User deleted successfully!");

        await loadAdminData();

    } catch (error) {
        alert(error.message);
    }
}

// Restore existing login session
if (token) {
    loadCurrentUser();
}
