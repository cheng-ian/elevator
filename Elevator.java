import java.util.LinkedList;

public class Elevator {
    public enum Direction {
        UP, DOWN, ANY
    }

    private static class Request {
        final int floor;
        final Direction direction;
        final boolean fromInside;

        Request(int floor, Direction direction, boolean fromInside) {
            this.floor = floor;
            this.direction = direction;
            this.fromInside = fromInside;
        }
    }

    private final long timePerFloor;
    private final boolean verbose;
    private final int minFloor;
    private final int maxFloor;

    private int currentFloor;
    private Direction currentDirection; // UP, DOWN, or null
    private long accumulatedMs;
    private final LinkedList<Request> requestQueue;

    public Elevator(long timePerFloor, boolean verbose, int minFloor, int maxFloor) {
        this.timePerFloor = timePerFloor;
        this.verbose = verbose;
        this.minFloor = minFloor;
        this.maxFloor = maxFloor;

        if (minFloor > maxFloor) {
            throw new IllegalArgumentException("minFloor must be <= maxFloor");
        }
        if (0 < minFloor || 0 > maxFloor) {
            throw new IllegalArgumentException("Starting floor 0 must be within [minFloor, maxFloor]");
        }

        this.currentFloor = 0;
        this.currentDirection = null;
        this.accumulatedMs = 0L;
        this.requestQueue = new LinkedList<>();
    }

    public int peekCurrentFloor() {
        return currentFloor;
    }

    // external call: someone outside presses a button with direction
    public void callElevator(int floor, Direction direction) {
        if (floor < minFloor || floor > maxFloor) {
            throw new IllegalArgumentException("Requested floor " + floor + " is outside bounds [" + minFloor + ", " + maxFloor + "]");
        }
        requestQueue.add(new Request(floor, direction, false));
    }

    // internal request: passenger inside presses a floor button (higher priority)
    public void requestFloorFromInside(int floor) {
        if (floor < minFloor || floor > maxFloor) {
            throw new IllegalArgumentException("Requested floor " + floor + " is outside bounds [" + minFloor + ", " + maxFloor + "]");
        }
        requestQueue.add(new Request(floor, Direction.ANY, true));
    }

    // advance the simulation by 1 millisecond
    public void onTick() {

        accumulatedMs += 1;

        while (accumulatedMs >= timePerFloor) {
            accumulatedMs -= timePerFloor;

            // Pick next target if idle
            if (currentDirection == null) {
                Request nextRequest = selectNextRequest();
                if (nextRequest == null) {
                    return; // nothing to do
                }
                setDirectionToTarget(nextRequest);
            }

            // check if there are stops at current floor
            checkAndServiceCurrentFloor();

            //  if idle now, loop again to pick next target
            if (currentDirection == null) {
                continue;
            }

            // move one floor in current direction
            int step;
            if (currentDirection == Direction.UP) {
                step = 1;
            } else {
                step = -1;
            }
            currentFloor += step;
            if (verbose) {
                System.out.println("Moved to floor " + currentFloor);
            }

            // check if we arrived at any destination
            checkAndServiceCurrentFloor();
        }
    }

    // set direction to target and log if verbose
    private void setDirectionToTarget(Request request) {
        int targetFloor = request.floor;
        if (targetFloor > currentFloor) {
            currentDirection = Direction.UP;
        } else if (targetFloor < currentFloor) {
            currentDirection = Direction.DOWN;
        } else {
            currentDirection = null;
        }
        if (verbose && currentDirection != null) {
            String requestType;
            if (request.fromInside) {
                requestType = "INSIDE";
            } else {
                requestType = "OUTSIDE";
            }
            System.out.println("Starting move: from floor " + currentFloor + " to " + targetFloor + 
                             " [" + requestType + "]");
        }
    }

    // service all requests at current floor that match direction or are from inside
    private void checkAndServiceCurrentFloor() {
        boolean servicedAny = false;

        for (int i = requestQueue.size() - 1; i >= 0; i--) {
            Request req = requestQueue.get(i);
            if (req.floor == currentFloor) {
                // inside requests always get serviced
                // outside requests only if direction matches or elevator is changing direction
                if (req.fromInside || matchesDirection(req) || shouldChangeDirection()) {
                    if (verbose) {
                        System.out.println("Arrived at floor " + currentFloor + 
                                         " [" + (req.fromInside ? "INSIDE" : "OUTSIDE") + " request]");
                    }
                    requestQueue.remove(i);
                    servicedAny = true;
                }
            }
        }

        // if we serviced requests or have no more requests in current direction, reconsider direction
        if (servicedAny || !hasRequestsInDirection(currentDirection)) {
            // immediately pick next target instead of wasting a tick
            Request nextRequest = selectNextRequest();
            if (nextRequest != null) {
                setDirectionToTarget(nextRequest);
            } else {
                currentDirection = null;
            }
        }
    }

    // Select next request with priority: inside requests first, then direction-compatible outside requests
    private Request selectNextRequest() {
        // first internal requests
        for (Request req : requestQueue) {
            if (req.fromInside) {
                requestQueue.remove(req);
                return req;
            }
        }

        // continue in current direction if we have compatible requests
        if (currentDirection != null) {
            for (Request req : requestQueue) {
                if (matchesDirection(req)) {
                    requestQueue.remove(req);
                    return req;
                }
            }
        }

        // lastly any external request
        if (!requestQueue.isEmpty()) {
            return requestQueue.poll();
        }

        return null;
    }

    private boolean matchesDirection(Request req) {
        if (currentDirection == null) {
            return true;
        }
        if (req.direction == Direction.ANY) {
            return true;
        }
        if (currentDirection == Direction.UP) {
            return req.floor >= currentFloor && (req.direction == Direction.UP || req.direction == Direction.ANY);
        } else {
            return req.floor <= currentFloor && (req.direction == Direction.DOWN || req.direction == Direction.ANY);
        }
    }

    private boolean hasRequestsInDirection(Direction dir) {
        if (dir == null) {
            return false;
        }
        for (Request req : requestQueue) {
            if (dir == Direction.UP && req.floor > currentFloor) {
                return true;
            }
            if (dir == Direction.DOWN && req.floor < currentFloor) {
                return true;
            }
        }
        return false;
    }

    private boolean shouldChangeDirection() {
        // change direction if no more requests ahead
        return !hasRequestsInDirection(currentDirection);
    }
}


