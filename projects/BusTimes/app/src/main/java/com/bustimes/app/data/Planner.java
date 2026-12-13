package com.bustimes.app.data;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

/**
 * Journey planner: round based earliest-arrival search (RAPTOR style) over
 * the patterns of the timetable. Round k = journeys with at most k rides.
 */
public final class Planner {
    public static final int INF = 1073741823;

    public static final class Leg {
        public boolean walk;
        public int fromStop = -1, toStop = -1;
        public int dep, arr, metres;
        public int pat, line, boardPos, alightPos, shift, g, tr;
        public String head;
    }

    public static final class Journey {
        public Leg[] legs;
        public int dep, arr, rides, walkMin;
    }

    private final Dat dat;
    /** Maximum number of rides (transfers + 1). */
    public int maxRounds = 3;
    public int destLat, destLon;
    public volatile boolean cancel;

    private int day, dayPrev, dayNext;
    private int[] dStop, dWalk;

    // per-slot state (a "slot" is a stop touched by the search)
    private int n, cap;
    private HashMap<Integer, Integer> index = new HashMap<Integer, Integer>();
    private int[] sid, best, prevBest, prevRound;
    private int[][] arr, pPat, pTrip, pBoard, pFrom;
    private boolean[] markA, markB;
    private int bestTarget;

    // result of earliest()
    private int fg, ft, fShift, fdep;

    public Planner(Dat d) {
        dat = d;
    }

    /** Walking minutes for a straight-line distance (25% detour, 75 m/min). */
    public static int walkMin(int metres) {
        return (((metres * 5) / 4) + 75 - 1) / 75;
    }

    private void alloc(int c) {
        int rounds = maxRounds + 1;
        int[] nsid = new int[c], nbest = new int[c], npb = new int[c], npr = new int[c];
        int[][] narr = new int[rounds][c], npp = new int[rounds][c], npt = new int[rounds][c],
                npbd = new int[rounds][c], npf = new int[rounds][c];
        boolean[] nma = new boolean[c], nmb = new boolean[c];
        if (sid != null) {
            System.arraycopy(sid, 0, nsid, 0, n);
            System.arraycopy(best, 0, nbest, 0, n);
            System.arraycopy(prevBest, 0, npb, 0, n);
            System.arraycopy(prevRound, 0, npr, 0, n);
            System.arraycopy(markA, 0, nma, 0, n);
            System.arraycopy(markB, 0, nmb, 0, n);
            for (int r = 0; r < rounds; r++) {
                System.arraycopy(arr[r], 0, narr[r], 0, n);
                System.arraycopy(pPat[r], 0, npp[r], 0, n);
                System.arraycopy(pTrip[r], 0, npt[r], 0, n);
                System.arraycopy(pBoard[r], 0, npbd[r], 0, n);
                System.arraycopy(pFrom[r], 0, npf[r], 0, n);
            }
        }
        sid = nsid; best = nbest; prevBest = npb; prevRound = npr;
        arr = narr; pPat = npp; pTrip = npt; pBoard = npbd; pFrom = npf;
        markA = nma; markB = nmb;
        cap = c;
    }

    private int find(int stopId) {
        Integer s = index.get(stopId);
        return s == null ? -1 : s.intValue();
    }

    private int slot(int stopId) {
        Integer s = index.get(stopId);
        if (s != null) return s.intValue();
        if (n == cap) alloc(cap * 2);
        int i = n++;
        index.put(stopId, i);
        sid[i] = stopId;
        best[i] = INF;
        prevBest[i] = INF;
        prevRound[i] = -1;
        for (int r = 0; r <= maxRounds; r++) arr[r][i] = INF;
        markA[i] = false;
        markB[i] = false;
        return i;
    }

    private int bound(int stopId) {
        return Dat.dist(dat.lat(stopId), dat.lon(stopId), destLat, destLon) / 1500;
    }

    /** Earliest trip of the pattern that serves position pos at or after time t. */
    private boolean earliest(Dat.Pat p, int pos, int t) {
        int bestT = INF;
        for (int g = 0; g < p.cum.length; g++) {
            int cum = p.cum[g][pos];
            int[] starts = p.start[g];
            int[] ds = p.ds[g];
            for (int shift = -1; shift <= 1; shift++) {
                int svc = shift == 0 ? day : (shift > 0 ? dayNext : dayPrev);
                int target = t - cum - shift * 1440;
                int lo = 0, hi = starts.length;
                while (lo < hi) {
                    int mid = (lo + hi) >> 1;
                    if (starts[mid] >= target) hi = mid;
                    else lo = mid + 1;
                }
                int tries = 0;
                for (int i = lo; i < starts.length && tries < 400; i++, tries++) {
                    int dep = starts[i] + cum + shift * 1440;
                    if (dep >= bestT) break;
                    if (dat.on(ds[i], svc)) {
                        bestT = dep;
                        fg = g;
                        ft = i;
                        fShift = shift;
                        break;
                    }
                }
            }
        }
        fdep = bestT;
        return bestT < INF;
    }

    /**
     * @param oStop  origin stops, {@code oWalk} walking minutes to each
     * @param dStop  destination stops, {@code dWalk} walking minutes from each
     * @param day    data-day index of the search day; dayPrev / dayNext the neighbouring data-days
     * @param t0     departure time in minutes after midnight of {@code day}
     */
    public List<Journey> plan(int[] oStop, int[] oWalk, int[] dStopIds, int[] dWalkMin,
                              int day, int dayPrev, int dayNext, int t0) throws IOException {
        cancel = false;
        this.day = day;
        this.dayPrev = dayPrev;
        this.dayNext = dayNext;
        this.dStop = dStopIds;
        this.dWalk = dWalkMin;
        sid = null;
        n = 0;
        index = new HashMap<Integer, Integer>();
        alloc(2048);
        dat.coords();
        bestTarget = INF;

        for (int i = 0; i < oStop.length; i++) {
            int s = slot(oStop[i]);
            int t = t0 + oWalk[i];
            if (t >= arr[0][s]) continue;
            arr[0][s] = t;
            best[s] = t;
            pPat[0][s] = -2;
            pFrom[0][s] = oWalk[i];
            markA[s] = true;
        }

        int[] roundBest = new int[maxRounds + 1];
        Arrays.fill(roundBest, INF);
        int[] qPat = new int[256];
        int[] qPos = new int[256];

        for (int k = 1; k <= maxRounds && !cancel; k++) {
            for (int s = 0; s < n; s++) {
                if (arr[k - 1][s] < prevBest[s]) {
                    prevBest[s] = arr[k - 1][s];
                    prevRound[s] = k - 1;
                }
            }
            // 1. collect the patterns passing the stops improved in the previous round
            HashMap<Integer, Integer> qIdx = new HashMap<Integer, Integer>();
            int qn = 0;
            for (int s = 0; s < n; s++) {
                if (!markA[s]) continue;
                markA[s] = false;
                if (bestTarget < INF && prevBest[s] + bound(sid[s]) >= bestTarget) continue;
                int[] lk = dat.links(sid[s]);
                for (int r = 0; r < lk[0]; r++) {
                    int pat = lk[1 + 2 * r];
                    int pos = lk[2 + 2 * r];
                    Integer q = qIdx.get(pat);
                    if (q != null) {
                        if (pos < qPos[q.intValue()]) qPos[q.intValue()] = pos;
                    } else {
                        if (qn == qPat.length) {
                            qPat = Arrays.copyOf(qPat, qn * 2);
                            qPos = Arrays.copyOf(qPos, qn * 2);
                        }
                        qPat[qn] = pat;
                        qPos[qn] = pos;
                        qIdx.put(pat, qn);
                        qn++;
                    }
                }
            }
            // 2. scan every pattern once, riding the earliest possible trip
            for (int qi = 0; qi < qn && !cancel; qi++) {
                Dat.Pat p = dat.pat(qPat[qi]);
                int g = -1, tr = 0, boardPos = 0, fromSlot = 0, fromRound = 0, base = 0, shift = 0;
                for (int pos = qPos[qi]; pos < p.stops.length; pos++) {
                    int stopId = p.stops[pos];
                    if (g >= 0) {
                        int at = base + p.cum[g][pos];
                        if (at < bestTarget && (bestTarget == INF || at + bound(stopId) < bestTarget)) {
                            int s = slot(stopId);
                            if (s >= 0 && at < best[s]) {
                                best[s] = at;
                                arr[k][s] = at;
                                pPat[k][s] = p.id;
                                pTrip[k][s] = (g << 16) | tr;
                                pBoard[k][s] = (boardPos << 8) | (fromRound << 2) | (shift + 1);
                                pFrom[k][s] = fromSlot;
                                markB[s] = true;
                            }
                        }
                    }
                    int s = find(stopId);
                    if (s >= 0 && prevBest[s] < INF && pos < p.stops.length - 1) {
                        int t = prevBest[s] + (prevRound[s] <= 0 ? 0 : 1);
                        int cur = g < 0 ? INF : base + p.cum[g][pos];
                        if (t <= cur && earliest(p, pos, t) && fdep < cur) {
                            g = fg;
                            tr = ft;
                            shift = fShift;
                            base = p.start[g][tr] + shift * 1440;
                            boardPos = pos;
                            fromSlot = s;
                            fromRound = prevRound[s];
                        }
                    }
                }
            }
            // 3. walking links from the stops reached by a ride
            int cnt = n;
            for (int s = 0; s < cnt && !cancel; s++) {
                if (!markB[s] || pPat[k][s] < 0) continue;
                int[] lk = dat.links(sid[s]);
                int b = 2 + 2 * lk[0];
                int nw = lk[b - 1];
                for (int j = 0; j < nw; j++) {
                    int ws = lk[b + 2 * j];
                    int wm = lk[b + 1 + 2 * j];
                    int t = arr[k][s] + wm;
                    if (t >= bestTarget) continue;
                    if (bestTarget < INF && t + bound(ws) >= bestTarget) continue;
                    int s2 = slot(ws);
                    if (s2 < 0 || t >= best[s2]) continue;
                    best[s2] = t;
                    arr[k][s2] = t;
                    pPat[k][s2] = -1;
                    pFrom[k][s2] = s;
                    pBoard[k][s2] = wm;
                    markB[s2] = true;
                }
            }
            // 4. destination reached?
            for (int i = 0; i < dStop.length; i++) {
                int s = find(dStop[i]);
                if (s < 0 || arr[k][s] >= INF) continue;
                int t = arr[k][s] + dWalk[i];
                if (t < roundBest[k]) roundBest[k] = t;
                if (t < bestTarget) bestTarget = t;
            }
            boolean any = false;
            for (int s = 0; s < n; s++) {
                markA[s] = markB[s];
                markB[s] = false;
                if (markA[s]) any = true;
            }
            if (!any) break;
        }

        List<Journey> out = new ArrayList<Journey>();
        int last = INF;
        for (int k = 1; k <= maxRounds; k++) {
            if (roundBest[k] < last) {
                Journey j = build(k, roundBest[k]);
                if (j != null) {
                    out.add(j);
                    last = roundBest[k];
                }
            }
        }
        return out;
    }

    private Journey build(int k, int finalT) throws IOException {
        int slot = -1;
        for (int i = 0; i < dStop.length; i++) {
            int s = find(dStop[i]);
            if (s >= 0 && arr[k][s] < INF && arr[k][s] + dWalk[i] == finalT) {
                slot = s;
                break;
            }
        }
        if (slot < 0) return null;
        ArrayList<Leg> legs = new ArrayList<Leg>();
        Leg w = new Leg();
        w.walk = true;
        w.fromStop = sid[slot];
        w.dep = arr[k][slot];
        w.arr = finalT;
        legs.add(w);
        int r = k;
        for (int guard = 0; guard < 40; guard++) {
            int pp = pPat[r][slot];
            if (pp == -2) {
                Leg l = new Leg();
                l.walk = true;
                l.toStop = sid[slot];
                l.arr = arr[r][slot];
                l.dep = l.arr - pFrom[r][slot];
                legs.add(0, l);
                break;
            }
            if (pp == -1) {
                int from = pFrom[r][slot];
                Leg l = new Leg();
                l.walk = true;
                l.fromStop = sid[from];
                l.toStop = sid[slot];
                l.arr = arr[r][slot];
                l.dep = arr[r][from];
                legs.add(0, l);
                slot = from;
                continue;
            }
            Dat.Pat p = dat.pat(pp);
            int g = pTrip[r][slot] >>> 16;
            int tr = pTrip[r][slot] & 65535;
            int pb = pBoard[r][slot];
            int boardPos = pb >>> 8;
            int prevR = (pb >> 2) & 63;
            int shift = (pb & 3) - 1;
            int tripStart = p.start[g][tr] + shift * 1440;
            Leg l = new Leg();
            l.pat = pp;
            l.line = p.line;
            l.head = p.head;
            l.boardPos = boardPos;
            l.fromStop = p.stops[boardPos];
            l.toStop = sid[slot];
            l.shift = shift;
            l.g = g;
            l.tr = tr;
            l.dep = tripStart + p.cum[g][boardPos];
            l.arr = arr[r][slot];
            for (int i = boardPos; i < p.stops.length; i++) {
                if (p.stops[i] == sid[slot] && tripStart + p.cum[g][i] == l.arr) {
                    l.alightPos = i;
                    break;
                }
            }
            legs.add(0, l);
            slot = pFrom[r][slot];
            r = prevR;
        }
        Journey j = new Journey();
        j.legs = legs.toArray(new Leg[legs.size()]);
        j.dep = j.legs[0].dep;
        j.arr = finalT;
        for (int i = 0; i < j.legs.length; i++) {
            if (j.legs[i].walk) j.walkMin += j.legs[i].arr - j.legs[i].dep;
            else j.rides++;
        }
        // push the first walk as late as possible (right before boarding)
        if (j.legs.length > 1 && j.legs[0].walk && !j.legs[1].walk) {
            int d = j.legs[0].arr - j.legs[0].dep;
            j.legs[0].arr = j.legs[1].dep;
            j.legs[0].dep = j.legs[1].dep - d;
            j.dep = j.legs[0].dep;
        }
        return j;
    }

    public void free() {
        sid = null;
        best = prevBest = prevRound = null;
        arr = pPat = pTrip = pBoard = pFrom = null;
        markA = markB = null;
        index = new HashMap<Integer, Integer>();
        n = cap = 0;
    }
}