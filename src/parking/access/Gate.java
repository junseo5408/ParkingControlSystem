package parking.access;

import parking.enumeration.GateDirection;

/** «entity» 출입구. 연관: Gate 1 — 1 Barrier */
public class Gate {
    private final String gateId;
    private final GateDirection direction;

    public Gate(String gateId, GateDirection direction) {
        this.gateId = gateId;
        this.direction = direction;
    }

    public String getGateId() { return gateId; }
    public GateDirection getDirection() { return direction; }

    @Override public String toString() { return gateId + "(" + direction + ")"; }
}
