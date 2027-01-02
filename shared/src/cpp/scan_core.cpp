#include "scan_core.h"

#include <algorithm>
#include <array>
#include <cmath>
#include <stdexcept>
#include <vector>

#include <opencv2/imgcodecs.hpp>
#include <opencv2/imgproc.hpp>

namespace scanner {
namespace {

constexpr int kDetectSide = 640;
constexpr double kMinAreaFraction = 0.08;
constexpr float kBorderSupport = 0.55f;
constexpr float kStepFull = 25;
constexpr float kLeastEdge = 0.58f;
constexpr float kHeaderEdge = 0.6f;
constexpr float kPageEndEdge = 0.7f;
constexpr float kRimEdge = 0.4f;
constexpr double kEdgeStep = 0.02;
constexpr double kPaperBlur = 3.0;
constexpr double kWhite = 0.9;
constexpr double kEcoLevel = 0.72;
constexpr double kEcoGain = 3.5;
constexpr double kInkNoise = 12;
constexpr double kPaperSpread = 10;
constexpr int kFewestLetters = 12;
constexpr float kBandShape = 3.5f;

const Quad kFullFrame = {cv::Point2f(0, 0), cv::Point2f(1, 0), cv::Point2f(1, 1), cv::Point2f(0, 1)};

float dist(const cv::Point2f& a, const cv::Point2f& b) { return std::hypot(a.x - b.x, a.y - b.y); }

cv::Mat limitSide(const cv::Mat& src, int maxSide) {
    const int side = std::max(src.cols, src.rows);
    if (maxSide <= 0 || side <= maxSide) return src;
    const double s = static_cast<double>(maxSide) / side;
    cv::Mat out;
    cv::resize(src, out, cv::Size(std::max(1, cvRound(src.cols * s)), std::max(1, cvRound(src.rows * s))), 0, 0,
               cv::INTER_AREA);
    return out;
}

// Clockwise from the corner nearest the origin. Sorting by angle stays correct for strongly rotated pages,
// where the usual min/max of x+y and x-y can pick one corner twice.
Quad orderCorners(std::vector<cv::Point2f> pts) {
    cv::Point2f c(0, 0);
    for (const auto& p : pts) c += p;
    c *= 0.25f;
    std::sort(pts.begin(), pts.end(), [&](const cv::Point2f& a, const cv::Point2f& b) {
        return std::atan2(a.y - c.y, a.x - c.x) < std::atan2(b.y - c.y, b.x - c.x);
    });
    int first = 0;
    for (int i = 1; i < 4; ++i) {
        if (pts[i].x + pts[i].y < pts[first].x + pts[first].y) first = i;
    }
    Quad q;
    for (int i = 0; i < 4; ++i) q[i] = pts[(first + i) % 4];
    return q;
}

// Edges of the photo with their direction. Text is closed away first, so what is left is mostly outlines.
struct EdgeField {
    cv::Mat mask, gx, gy, colour;
};

EdgeField outlineEdges(const cv::Mat& bgr) {
    cv::Mat closed, lab;
    cv::morphologyEx(bgr, closed, cv::MORPH_CLOSE, cv::getStructuringElement(cv::MORPH_RECT, {9, 9}));
    cv::cvtColor(closed, lab, cv::COLOR_BGR2Lab);
    std::vector<cv::Mat> channels;
    cv::split(lab, channels);
    EdgeField f{cv::Mat::zeros(bgr.size(), CV_8U), cv::Mat::zeros(bgr.size(), CV_32F), cv::Mat::zeros(bgr.size(), CV_32F), {}};
    cv::GaussianBlur(lab, f.colour, {5, 5}, 0);
    cv::Mat strongest = cv::Mat::zeros(bgr.size(), CV_32F);
    for (const auto& ch : channels) {
        cv::Mat e, gx, gy, m;
        cv::Canny(ch, e, 8, 24);
        f.mask |= e;
        cv::Sobel(ch, gx, CV_32F, 1, 0);
        cv::Sobel(ch, gy, CV_32F, 0, 1);
        cv::magnitude(gx, gy, m);
        const cv::Mat stronger = m > strongest;
        gx.copyTo(f.gx, stronger);
        gy.copyTo(f.gy, stronger);
        m.copyTo(strongest, stronger);
    }
    return f;
}

bool onBorder(const cv::Point2f& p, cv::Size s) { return p.x <= 2 || p.y <= 2 || p.x >= s.width - 3 || p.y >= s.height - 3; }

float colourStep(const cv::Mat& lab, const cv::Point2f& p, const cv::Point2f& offset) {
    const auto at = [&](const cv::Point2f& q) {
        return lab.at<cv::Vec3b>(std::clamp(cvRound(q.y), 0, lab.rows - 1), std::clamp(cvRound(q.x), 0, lab.cols - 1));
    };
    const cv::Vec3b a = at(p + offset), b = at(p - offset);
    return std::hypot(static_cast<float>(a[0] - b[0]), static_cast<float>(a[1] - b[1]), static_cast<float>(a[2] - b[2]));
}

struct SideMatch {
    float edge = 0;    // share that lies on an edge running the same way
    float step = 0;    // the same, weighted by how much the colour changes there
    float border = 0;  // share along the photo border
    std::vector<cv::Vec3b> inside;

    // A page may be cut off by the photo, but the border is no evidence, so it counts for a fixed part.
    float support() const { return edge + kBorderSupport * border; }
};

// Text and patterns crossing a side do not count. [bend] is how far its middle stands out, as a share of its length.
SideMatch matchSide(const cv::Point2f& a, const cv::Point2f& b, float bend, const EdgeField& f) {
    SideMatch match;
    const float len = dist(a, b);
    if (len < 1) return match;
    const cv::Point2f along = (b - a) / len, inward(-along.y, along.x);
    const int steps = std::max(8, static_cast<int>(len / 3));
    for (int s = 0; s <= steps; ++s) {
        const float t = static_cast<float>(s) / steps;
        const cv::Point2f p = a + (b - a) * t + inward * (bend * len * 4 * t * (1 - t));
        const cv::Point2f in = p + inward * 6;
        match.inside.push_back(f.colour.at<cv::Vec3b>(std::clamp(cvRound(in.y), 0, f.colour.rows - 1), std::clamp(cvRound(in.x), 0, f.colour.cols - 1)));
        if (onBorder(p, f.mask.size())) {
            match.border += 1;
            continue;
        }
        for (int d = -2; d <= 2; ++d) {
            const int x = cvRound(p.x + inward.x * d), y = cvRound(p.y + inward.y * d);
            if (x < 0 || y < 0 || x >= f.mask.cols || y >= f.mask.rows || !f.mask.at<uchar>(y, x)) continue;
            const float gx = f.gx.at<float>(y, x), gy = f.gy.at<float>(y, x);
            if (std::abs(gx * inward.x + gy * inward.y) < 0.9f * std::hypot(gx, gy)) continue;
            match.edge += 1;
            match.step += std::min(1.f, colourStep(f.colour, p, inward * 6) / kStepFull);
            break;
        }
    }
    for (float* share : {&match.edge, &match.step, &match.border}) *share /= static_cast<float>(steps + 1);
    return match;
}

// Paper is seldom flat, so its sides may be slightly bent.
SideMatch matchBentSide(const cv::Point2f& a, const cv::Point2f& b, const EdgeField& f) {
    SideMatch best;
    float most = -1;
    for (const float bend : {0.f, -0.0135f, 0.0135f, -0.027f, 0.027f, -0.04f, 0.04f}) {
        SideMatch match = matchSide(a, b, bend, f);
        const float worth = match.support() - std::abs(bend);
        if (worth <= most) continue;
        most = worth;
        best = std::move(match);
    }
    return best;
}

// 0 when the paper along all sides has one colour, up to 1 when other things lie inside the sides too.
float unevenness(const std::vector<cv::Vec3b>& colours) {
    std::array<float, 3> usual{};
    std::vector<uchar> values(colours.size());
    for (int c = 0; c < 3; ++c) {
        std::transform(colours.begin(), colours.end(), values.begin(), [&](const cv::Vec3b& colour) { return colour[c]; });
        std::nth_element(values.begin(), values.begin() + values.size() / 2, values.end());
        usual[c] = values[values.size() / 2];
    }
    float sum = 0;
    for (const auto& colour : colours) {
        // Light falls off across a page, so lightness counts less than tint.
        sum += std::min(1.f, std::hypot(0.7f * (colour[0] - usual[0]), colour[1] - usual[1], colour[2] - usual[2]) / 30);
    }
    return sum / static_cast<float>(colours.size());
}

// 1 when every corner is square, falling off as they skew.
float squareness(const Quad& q) {
    float worst = 0;
    for (int i = 0; i < 4; ++i) {
        const cv::Point2f u = q[(i + 3) % 4] - q[i], v = q[(i + 1) % 4] - q[i];
        const float len = std::hypot(u.x, u.y) * std::hypot(v.x, v.y);
        if (len < 1) return 0;
        worst = std::max(worst, std::abs(u.dot(v)) / len);
    }
    return std::max(0.f, 1 - worst);
}

void collect(const cv::Mat& mask, std::vector<Quad>& found) {
    std::vector<std::vector<cv::Point>> contours;
    cv::findContours(mask, contours, cv::RETR_LIST, cv::CHAIN_APPROX_SIMPLE);
    const double imageArea = static_cast<double>(mask.total());
    for (const auto& contour : contours) {
        if (contour.size() < 4) continue;
        std::vector<cv::Point> hull;
        cv::convexHull(contour, hull);
        const double hullArea = cv::contourArea(hull);
        if (hullArea < imageArea * kMinAreaFraction) continue;

        // Loosen the tolerance until the outline collapses to four corners.
        std::vector<cv::Point> poly;
        const double perimeter = cv::arcLength(hull, true);
        for (double eps = 0.015; eps <= 0.08; eps += 0.01) {
            cv::approxPolyDP(hull, poly, eps * perimeter, true);
            if (poly.size() <= 4) break;
        }
        if (poly.size() != 4 || !cv::isContourConvex(poly)) continue;

        const double area = cv::contourArea(poly);
        const float areaShare = static_cast<float>(area / imageArea);
        if (areaShare < kMinAreaFraction || areaShare > 0.985f) continue;

        const Quad quad = orderCorners({poly.begin(), poly.end()});
        if (squareness(quad) < 0.35f) continue;
        found.push_back(quad);
    }
}

using Line = std::array<cv::Point2f, 2>;

cv::Point2f crossing(const Line& p, const Line& q) {
    const cv::Point2f r = p[1] - p[0], s = q[1] - q[0];
    const float d = r.cross(s);
    if (std::abs(d) < 1e-3f) return {-1e6f, -1e6f};
    return p[0] + r * ((q[0] - p[0]).cross(s) / d);
}

// Long straight outlines, stretched to the photo's edges, plus the photo's own two edges.
// [flat] picks the ones closer to horizontal.
std::vector<Line> sideCandidates(const std::vector<cv::Vec4i>& segments, cv::Size size, bool flat) {
    const float reach = static_cast<float>((flat ? size.width : size.height) - 1);
    const float depth = static_cast<float>((flat ? size.height : size.width) - 1);
    std::vector<std::array<float, 3>> found;  // offset at both ends, length
    for (const auto& s : segments) {
        cv::Point2f a(s[0], s[1]), b(s[2], s[3]);
        if ((std::abs(b.x - a.x) >= std::abs(b.y - a.y)) != flat) continue;
        if (!flat) std::swap(a.x, a.y), std::swap(b.x, b.y);
        const float slope = (b.y - a.y) / (b.x - a.x), start = a.y - a.x * slope;
        found.push_back({start, start + slope * reach, dist(a, b)});
    }
    std::sort(found.begin(), found.end(), [](const auto& a, const auto& b) { return a[2] > b[2]; });
    std::vector<std::array<float, 3>> kept = {{0, 0, 0}, {depth, depth, 0}};
    for (const auto& c : found) {
        const bool known = std::any_of(kept.begin(), kept.end(), [&](const auto& k) {
            return std::abs(k[0] - c[0]) < 4 && std::abs(k[1] - c[1]) < 4;
        });
        if (!known) kept.push_back(c);
        if (kept.size() >= 18) break;
    }
    std::vector<Line> lines;
    for (const auto& k : kept) {
        lines.push_back(flat ? Line{cv::Point2f(0, k[0]), cv::Point2f(reach, k[1])}
                             : Line{cv::Point2f(k[0], 0), cv::Point2f(k[1], reach)});
    }
    return lines;
}

// Every plausible page made of two flat and two upright candidates.
void collectFromLines(const EdgeField& edges, std::vector<Quad>& found) {
    const cv::Size size = edges.mask.size();
    const int side = std::max(size.width, size.height);
    std::vector<cv::Vec4i> segments;
    cv::HoughLinesP(edges.mask, segments, 1, CV_PI / 180, side / 8, side / 7.0, side / 40.0);
    const auto flat = sideCandidates(segments, size, true), upright = sideCandidates(segments, size, false);
    const auto inside = [&](cv::Point2f& p) {
        // A corner may lie just outside the photo.
        const float slack = side * 0.1f;
        if (p.x < -slack || p.y < -slack || p.x > size.width - 1 + slack || p.y > size.height - 1 + slack) return false;
        p.x = std::clamp(p.x, 0.f, size.width - 1.f);
        p.y = std::clamp(p.y, 0.f, size.height - 1.f);
        return true;
    };
    for (const auto& top : flat) {
        for (const auto& bottom : flat) {
            if (bottom[0].y + bottom[1].y - top[0].y - top[1].y < size.height * 0.5f) continue;
            for (const auto& left : upright) {
                Quad q;
                q[0] = crossing(top, left);
                q[3] = crossing(bottom, left);
                if (!inside(q[0]) || !inside(q[3])) continue;
                for (const auto& right : upright) {
                    if (right[0].x + right[1].x - left[0].x - left[1].x < size.width * 0.5f) continue;
                    q[1] = crossing(top, right);
                    q[2] = crossing(bottom, right);
                    if (!inside(q[1]) || !inside(q[2]) || squareness(q) < 0.6f) continue;
                    found.push_back(q);
                }
            }
        }
    }
}

struct PageScore {
    float value;
    float edge;  // how clearly the sides stand out
};

// The weights were fitted to drawn scenes: bent, cut off and pale pages in front of shelves, patterns and desks.
PageScore scorePage(const Quad& q, const EdgeField& edges) {
    const auto area = static_cast<float>(cv::contourArea(std::vector<cv::Point2f>(q.begin(), q.end())) / static_cast<double>(edges.mask.total()));
    float edge = 0, step = 0, border = 0, weakest = 1;
    std::vector<cv::Vec3b> inside;
    for (int i = 0; i < 4; ++i) {
        const SideMatch side = matchBentSide(q[i], q[(i + 1) % 4], edges);
        edge += side.edge / 4;
        step += side.step / 4;
        border += side.border / 4;
        weakest = std::min(weakest, side.support());
        inside.insert(inside.end(), side.inside.begin(), side.inside.end());
    }
    if (inside.empty()) return {0, 0};
    return {0.55f * edge + 0.27f * weakest + 0.04f * border - 0.3f * unevenness(inside) + 0.63f * std::sqrt(area),
            0.5f * edge + 0.5f * step + 0.4f * border};
}

// The best of [candidates] that shares three sides with [page] and whose side [i] lies further out than the page's,
// or further in when [outwards] is false. [fits] gives how well a candidate suits, 0 when it does not.
template <typename Fits>
Quad withOtherEnd(const Quad& page, const std::vector<Quad>& candidates, const EdgeField& edges, bool outwards, Fits fits) {
    const float near = static_cast<float>(std::max(edges.mask.cols, edges.mask.rows)) * 0.03f;
    const float least = outwards ? near : near * 0.7f;
    Quad best = page;
    float most = 0;
    for (const auto& c : candidates) {
        for (int i = 0; i < 4; ++i) {
            const int next = (i + 1) % 4, opposite = (i + 2) % 4, last = (i + 3) % 4;
            if (dist(c[opposite], page[opposite]) > near || dist(c[last], page[last]) > near) continue;
            const Quad& longer = outwards ? c : page;
            const Quad& shorter = outwards ? page : c;
            const float strip = dist(longer[i], longer[last]) - dist(shorter[i], shorter[last]);
            const float otherStrip = dist(longer[next], longer[opposite]) - dist(shorter[next], shorter[opposite]);
            if (strip < least || otherStrip < least || strip > dist(page[i], page[last]) * 0.35f) continue;
            const auto alongStrip = [&](int corner, int base, float length) {
                const cv::Point2f end = longer[corner];
                return matchSide(end + (longer[base] - end) * (length / dist(end, longer[base])), end, 0, edges);
            };
            const float worth = fits(c, i, alongStrip(i, last, strip), alongStrip(next, opposite, otherStrip));
            if (worth <= most) continue;
            most = worth;
            best = c;
        }
    }
    return best;
}

// A coloured band along one side of a page ends in an edge of its own, which is then taken for the end of the page.
// The page goes on when both neighbouring sides run on up to another clear edge.
Quad withHeader(const Quad& page, const std::vector<Quad>& candidates, const EdgeField& edges) {
    return withOtherEnd(page, candidates, edges, true, [&](const Quad& c, int i, const SideMatch& strip, const SideMatch& otherStrip) {
        const int next = (i + 1) % 4, opposite = (i + 2) % 4, last = (i + 3) % 4;
        const float end = matchBentSide(c[i], c[next], edges).edge;
        if (std::min({strip.edge + strip.border, otherStrip.edge + otherStrip.border, end}) < kHeaderEdge) return 0.f;
        return end + matchSide(c[last], c[i], 0, edges).support() + matchSide(c[next], c[opposite], 0, edges).support();
    });
}

// The edge of a thing behind the page can be taken for its end. The neighbouring sides then stop before it.
Quad withoutRim(const Quad& page, const std::vector<Quad>& candidates, const EdgeField& edges) {
    return withOtherEnd(page, candidates, edges, false, [&](const Quad& c, int i, const SideMatch& strip, const SideMatch& otherStrip) {
        const int next = (i + 1) % 4, opposite = (i + 2) % 4, last = (i + 3) % 4;
        const float visible = 2 - strip.border - otherStrip.border;
        if (visible < 0.5f || (strip.edge + otherStrip.edge) / visible > kRimEdge) return 0.f;
        const float end = matchBentSide(c[i], c[next], edges).edge;
        if (end < kPageEndEdge) return 0.f;
        return end + matchBentSide(c[last], c[i], edges).support() + matchBentSide(c[next], c[opposite], edges).support();
    });
}

// Small closing removes text but keeps large solid areas (photos, stamps, colour blocks), which would then be taken
// for shadow and washed out. A wide closing sees past them: whatever is much darker there and stands clear of the
// border is printed, so its background is filled in from the paper around it. Shadows reach the border or are wider.
void fillPrintedAreas(cv::Mat& bg) {
    const int side = std::max(bg.cols, bg.rows);
    const int wide = std::max(31, side / 4) | 1;
    cv::Mat paper;
    cv::morphologyEx(bg, paper, cv::MORPH_CLOSE, cv::getStructuringElement(cv::MORPH_RECT, {wide, wide}));

    std::vector<cv::Mat> now, clean;
    cv::split(bg, now);
    cv::split(paper, clean);
    cv::Mat printed = cv::Mat::zeros(bg.size(), CV_8U);
    for (size_t i = 0; i < now.size(); ++i) {
        cv::Mat limit;
        clean[i].convertTo(limit, CV_8U, 0.8);
        printed |= now[i] < limit;
    }

    cv::Mat labels, stats, centroids;
    const int count = cv::connectedComponentsWithStats(printed, labels, stats, centroids, 8, CV_32S);
    cv::Mat hole = cv::Mat::zeros(bg.size(), CV_8U);
    bool any = false;
    for (int i = 1; i < count; ++i) {
        const int x = stats.at<int>(i, cv::CC_STAT_LEFT), y = stats.at<int>(i, cv::CC_STAT_TOP);
        const int w = stats.at<int>(i, cv::CC_STAT_WIDTH), h = stats.at<int>(i, cv::CC_STAT_HEIGHT);
        if (x <= 1 || y <= 1 || x + w >= bg.cols - 1 || y + h >= bg.rows - 1) continue;
        hole.setTo(255, labels == i);
        any = true;
    }
    if (!any) return;
    cv::dilate(hole, hole, cv::getStructuringElement(cv::MORPH_ELLIPSE, {7, 7}));

    // Weighted blur over paper pixels only. In the middle of a large picture no paper is in reach, so a faint term
    // brings in the paper from farther away, and the wide closing where there is none at all.
    cv::Mat weight, values, base, sum, total, farSum, farTotal;
    cv::Mat(255 - hole).convertTo(weight, CV_32F, 1 / 255.0);
    bg.convertTo(values, CV_32F);
    paper.convertTo(base, CV_32F);
    std::vector<cv::Mat> lanes(bg.channels(), weight);
    cv::Mat weights;
    cv::merge(lanes, weights);
    const double sigma = side / 24.0;
    // So wide a blur takes seconds at full size and looks the same made small.
    const auto blurred = [&](const cv::Mat& from, cv::Mat& to, double width, int shrink) {
        const cv::Mat small = limitSide(from, side / shrink);
        cv::GaussianBlur(small, to, {0, 0}, width / shrink);
        cv::resize(to, to, from.size(), 0, 0, cv::INTER_LINEAR);
    };
    const cv::Mat weighted = values.mul(weights);
    blurred(weighted, sum, sigma, 4);
    blurred(weights, total, sigma, 4);
    blurred(weighted, farSum, sigma * 3, 8);
    blurred(weights, farTotal, sigma * 3, 8);
    cv::divide(farSum + base * 0.002, farTotal + cv::Scalar::all(0.002), base);
    cv::Mat filled;
    cv::divide(sum + base * 0.002, total + cv::Scalar::all(0.002), filled);
    filled.convertTo(filled, CV_8U);
    filled.copyTo(bg, hole);
}

// Paper brightness without the ink: closing removes thin dark strokes, the blur removes what is left.
cv::Mat estimateSmallBackground(const cv::Mat& src) {
    const cv::Mat small = limitSide(src, 800);
    cv::Mat bg;
    const int k = std::max(9, std::max(small.cols, small.rows) / 22) | 1;
    cv::morphologyEx(small, bg, cv::MORPH_CLOSE, cv::getStructuringElement(cv::MORPH_ELLIPSE, {k, k}));
    fillPrintedAreas(bg);
    // Closing leaves the edge of a hard shadow where it is. More blur than this would leave a dark band along it.
    cv::medianBlur(bg, bg, 9);
    cv::GaussianBlur(bg, bg, {0, 0}, 1.2);
    return bg;
}

cv::Mat estimateBackground(const cv::Mat& src) {
    cv::Mat bg;
    cv::resize(estimateSmallBackground(src), bg, src.size(), 0, 0, cv::INTER_LINEAR);
    return bg;
}

// How far the colours behind the ink differ from each other. One lamp tints a whole page alike, a picture does not.
double colourSpread(const cv::Mat& bg) {
    cv::Mat values, lab;
    bg.convertTo(values, CV_32F, 1 / 255.0);
    cv::cvtColor(values, lab, cv::COLOR_BGR2Lab);
    const cv::Scalar mean = cv::mean(lab);
    double sum = 0;
    for (int y = 0; y < lab.rows; ++y) {
        const auto* row = lab.ptr<cv::Vec3f>(y);
        for (int x = 0; x < lab.cols; ++x) sum += std::hypot(row[x][1] - mean[1], row[x][2] - mean[2]);
    }
    return sum / static_cast<double>(lab.total());
}

// The light a page is divided by. A picture that fills the page has no paper to read it from, so there only the
// brightness of its wide surroundings counts, which leaves colours and dark areas as they are.
cv::Mat estimateLight(const cv::Mat& src) {
    cv::Mat light = estimateSmallBackground(src);
    const double picture = std::clamp((colourSpread(light) - kPaperSpread) / kPaperSpread, 0.0, 1.0);
    if (picture > 0) {
        std::vector<cv::Mat> ch;
        cv::split(light, ch);
        cv::Mat level = cv::max(cv::max(ch[0], ch[1]), ch[2]), wide;
        const int side = std::max(level.cols, level.rows);
        cv::morphologyEx(level, level, cv::MORPH_CLOSE, cv::getStructuringElement(cv::MORPH_RECT, {side / 3 | 1, side / 3 | 1}));
        cv::GaussianBlur(level, level, {0, 0}, side / 10.0);
        cv::merge(std::vector<cv::Mat>(3, level), wide);
        cv::addWeighted(wide, picture, light, 1 - picture, 0, light);
    }
    cv::Mat out;
    cv::resize(light, out, src.size(), 0, 0, cv::INTER_LINEAR);
    return out;
}

// Red and blue are swapped on purpose (0.11 R, 0.59 G, 0.30 B). It shows on coloured paper.
cv::Mat toGray(const cv::Mat& bgr) {
    cv::Mat gray;
    cv::cvtColor(bgr, gray, cv::COLOR_RGB2GRAY);
    return gray;
}

// Histogram of one channel, in fractions of the image. A reduced copy is enough and keeps full pages fast.
std::array<double, 256> histogram(const cv::Mat& channel) {
    std::array<double, 256> h{};
    const cv::Mat small = limitSide(channel, 400);
    for (int y = 0; y < small.rows; ++y) {
        const uchar* row = small.ptr<uchar>(y);
        for (int x = 0; x < small.cols; ++x) h[row[x]] += 1;
    }
    for (double& v : h) v /= static_cast<double>(small.total());
    return h;
}

int percentile(const std::array<double, 256>& h, double share) {
    double sum = 0;
    for (int i = 0; i < 256; ++i) {
        sum += h[i];
        if (sum >= share) return i;
    }
    return 255;
}

// Brightness of the paper under its own light. Gradual falloff is followed, but whatever lies behind a sharp edge
// (a hard shadow, a printed block, the desk) counts as content and takes the level of the paper around it.
cv::Mat litPaper(const cv::Mat& src) {
    const cv::Mat small = limitSide(src, 200);
    const int side = std::max(small.cols, small.rows);
    const int k = std::max(5, side / 22) | 1;
    cv::Mat bg;
    cv::morphologyEx(small, bg, cv::MORPH_CLOSE, cv::getStructuringElement(cv::MORPH_ELLIPSE, {k, k}));
    cv::medianBlur(bg, bg, 5);

    // Walk outwards from the brightest paper in steps of nearly equal brightness.
    const cv::Mat gray = bg.channels() == 1 ? bg : toGray(bg);
    cv::Mat level;
    gray.convertTo(level, CV_32F, 1, 1);
    cv::log(level, level);
    const int seed = cvRound(percentile(histogram(gray), 0.9) * 0.92);
    cv::Mat values;
    bg.convertTo(values, CV_32F);
    cv::Mat total = cv::Mat::zeros(values.size(), values.type());
    // How steep a shadow edge may be is a matter of degree, so the answer is averaged over a range of steps.
    for (const double share : {0.7, 1.0, 1.4}) {
        const cv::Scalar step(kEdgeStep * share);
        cv::Mat reached = cv::Mat::zeros(gray.rows + 2, gray.cols + 2, CV_8U);
        for (int y = 0; y < gray.rows; ++y) {
            for (int x = 0; x < gray.cols; ++x) {
                if (gray.at<uchar>(y, x) < seed || reached.at<uchar>(y + 1, x + 1)) continue;
                cv::floodFill(level, reached, {x, y}, cv::Scalar(), nullptr, step, step,
                              4 | cv::FLOODFILL_MASK_ONLY | (255 << 8));
            }
        }
        cv::Mat lit;
        cv::erode(reached(cv::Rect(1, 1, gray.cols, gray.rows)), lit, cv::getStructuringElement(cv::MORPH_RECT, {3, 3}));
        cv::Mat weight, weights, near, nearSum, far, farSum;
        lit.convertTo(weight, CV_32F, 1 / 255.0, 1e-4);
        cv::merge(std::vector<cv::Mat>(bg.channels(), weight), weights);
        const cv::Mat weighted = values.mul(weights);
        cv::GaussianBlur(weighted, near, {0, 0}, kPaperBlur);
        cv::GaussianBlur(weights, nearSum, {0, 0}, kPaperBlur);
        cv::GaussianBlur(weighted, far, {0, 0}, side / 8.0);
        cv::GaussianBlur(weights, farSum, {0, 0}, side / 8.0);
        cv::divide(far, farSum, far);
        cv::divide(near + far * 0.05, nearSum + cv::Scalar::all(0.05), near);
        total += near / 3;
    }
    cv::Mat near;
    total.convertTo(near, CV_8U);
    cv::resize(near, near, src.size(), 0, 0, cv::INTER_CUBIC);
    return near;
}

// [floor] is the darkest background taken at face value. It limits the gain, which keeps noise in deep shadow down.
cv::Mat divideByBackground(const cv::Mat& src, const cv::Mat& bg, double floor = 24) {
    cv::Mat safe, out;
    cv::max(bg, cv::Scalar::all(floor), safe);
    cv::divide(src, safe, out, 255.0);
    return out;
}

// Maps [black, white] to [0, 255] with a gamma in between.
cv::Mat levels(const cv::Mat& src, int black, int white, double gamma) {
    cv::Mat lut(1, 256, CV_8U);
    for (int i = 0; i < 256; ++i) {
        const double t = std::clamp((i - black) / static_cast<double>(white - black), 0.0, 1.0);
        lut.at<uchar>(i) = cv::saturate_cast<uchar>(255 * std::pow(t, gamma));
    }
    cv::Mat out;
    cv::LUT(src, lut, out);
    return out;
}

// How a flattened page is finished. Levels are shares of the paper's brightness.
struct Finish {
    double black, white;
    double ink;         // how much thin strokes are darkened, as a multiple of their contrast to the paper beside them
    double saturation;  // extra saturation for clearly coloured areas
};

constexpr Finish kEnhance = {0.16, 0.955, 1.3, 0.0};
constexpr Finish kMagicPro = {0.04, 0.88, 1.3, 0.2};
constexpr Finish kNoShadow = {0.0, 0.97, 0.6, 0.35};

int oddShare(const cv::Mat& img, int parts) { return std::max(3, std::max(img.cols, img.rows) / parts) | 1; }

cv::Mat square(int side) { return cv::getStructuringElement(cv::MORPH_RECT, {side, side}); }

// Solid areas and photos are wider than the kernel, so only strokes gain contrast.
cv::Mat finished(const cv::Mat& flat, const Finish& f) {
    cv::Mat depth;
    cv::morphologyEx(flat, depth, cv::MORPH_BLACKHAT, square(oddShare(flat, 110)));
    std::array<float, 256> level{};
    for (int i = 0; i < 256; ++i) {
        level[i] = static_cast<float>(255 * std::clamp((i / 255.0 - f.black) / (f.white - f.black), 0.0, 1.0));
    }
    const float ink = static_cast<float>(f.ink), saturation = static_cast<float>(f.saturation);
    const float noise = static_cast<float>(kInkNoise);
    cv::Mat out(flat.size(), CV_8UC3);
    cv::parallel_for_({0, flat.rows}, [&](const cv::Range& rows) {
        for (int y = rows.start; y < rows.end; ++y) {
            const auto* in = flat.ptr<cv::Vec3b>(y);
            const auto* hat = depth.ptr<cv::Vec3b>(y);
            auto* to = out.ptr<cv::Vec3b>(y);
            for (int x = 0; x < flat.cols; ++x) {
                float v[3], d[3];
                for (int c = 0; c < 3; ++c) {
                    v[c] = level[in[x][c]];
                    d[c] = std::max(hat[x][c] - noise, 0.f);
                }
                const float top = std::max({v[0], v[1], v[2], 1.f});
                const float chroma = 1 - std::min({v[0], v[1], v[2]}) / top;
                const float gain = 1 + saturation * std::clamp((chroma - 0.2f) / 0.3f, 0.f, 1.f);
                // The channel a coloured ink hardly absorbs is darkened least, which keeps blue ink blue.
                const float most = std::max({d[0], d[1], d[2], 1.f}), least = std::min({d[0], d[1], d[2]});
                const float shared = least * (most - least) / most;
                for (int c = 0; c < 3; ++c) {
                    to[x][c] = cv::saturate_cast<uchar>(top - (top - v[c]) * gain - ink * (d[c] - shared));
                }
            }
        }
    });
    return out;
}

// A watermark is pale and its strokes are wider than those of text. Closing with a kernel between the two leaves only
// the watermark, whose tint is then divided out of the photo. Everything else keeps its look, and so do pictures,
// which are wider than any stroke.
cv::Mat withoutWatermark(const cv::Mat& bgr) {
    const cv::Mat flat = divideByBackground(bgr, estimateLight(bgr), 85);
    const int wide = oddShare(bgr, 190);
    cv::Mat mark;
    cv::morphologyEx(flat, mark, cv::MORPH_CLOSE, cv::getStructuringElement(cv::MORPH_ELLIPSE, {wide, wide}));
    // Closing also drops the narrow tips of the watermark, so it is grown back over them.
    cv::erode(mark, mark, square(2 * wide + 1));
    cv::max(mark, flat, mark);
    cv::GaussianBlur(mark, mark, {0, 0}, 1.0);

    std::vector<cv::Mat> ch;
    cv::split(limitSide(mark, 800), ch);
    const cv::Mat tinted = cv::min(cv::min(ch[0], ch[1]), ch[2]) < 255 * 0.95;
    cv::Mat pictures;
    cv::morphologyEx(tinted, pictures, cv::MORPH_OPEN, square(oddShare(tinted, 16)));
    cv::dilate(pictures, pictures, square(oddShare(tinted, 60)));
    cv::resize(pictures, pictures, mark.size(), 0, 0, cv::INTER_NEAREST);
    mark.setTo(cv::Scalar::all(255), pictures);

    cv::Mat out(bgr.size(), CV_8UC3);
    cv::parallel_for_({0, bgr.rows}, [&](const cv::Range& rows) {
        for (int y = rows.start; y < rows.end; ++y) {
            const auto* in = bgr.ptr<cv::Vec3b>(y);
            const auto* tint = mark.ptr<cv::Vec3b>(y);
            auto* to = out.ptr<cv::Vec3b>(y);
            for (int x = 0; x < bgr.cols; ++x) {
                const float darkest = std::min({tint[x][0], tint[x][1], tint[x][2]}) / 255.f;
                const float share = std::clamp((darkest - 0.35f) / 0.15f, 0.f, 1.f) * std::clamp((0.95f - darkest) / 0.05f, 0.f, 1.f);
                for (int c = 0; c < 3; ++c) {
                    to[x][c] = cv::saturate_cast<uchar>(in[x][c] * (1 + share * (255.f / std::max<int>(tint[x][c], 77) - 1)));
                }
            }
        }
    });
    return out;
}

// Pens are mostly coloured and print is mostly black. Seen through its own colour an ink vanishes while black stays,
// so thin coloured strokes are replaced by their brightest channel.
cv::Mat withoutColouredInk(const cv::Mat& flat) {
    std::vector<cv::Mat> ch;
    cv::split(flat, ch);
    const cv::Mat brightest = cv::max(cv::max(ch[0], ch[1]), ch[2]);
    const cv::Mat chroma = brightest - cv::min(cv::min(ch[0], ch[1]), ch[2]);
    cv::Mat ink = chroma > 40, solid;
    const int wide = oddShare(flat, 70);
    cv::morphologyEx(ink, solid, cv::MORPH_OPEN, square(wide));
    cv::dilate(solid, solid, square(wide + 4));
    ink.setTo(0, solid);
    cv::morphologyEx(ink, ink, cv::MORPH_OPEN, square(2));
    cv::dilate(ink, ink, square(oddShare(flat, 200)));
    cv::Mat seen, out = flat.clone();
    cv::cvtColor(levels(brightest, 100, 165, 1.0), seen, cv::COLOR_GRAY2BGR);
    seen.copyTo(out, ink);
    return out;
}

// Real width/height ratio of the page, recovered from its perspective (Zhang & He, whiteboard scanning).
// Side lengths alone make a page photographed at an angle up to a third too wide. The focal length is assumed
// rather than solved for: a typical phone main camera sits near 0.75 x the long edge, and with that the ratio is
// within 1% for most shots, while solving for it breaks down whenever the camera tilts around a single axis.
double pageAspect(const Quad& px, cv::Size image) {
    const double w = std::max(dist(px[0], px[1]), dist(px[3], px[2]));
    const double h = std::max(dist(px[0], px[3]), dist(px[1], px[2]));
    const double simple = w / std::max(1.0, h);

    const double u0 = image.width / 2.0, v0 = image.height / 2.0;
    const cv::Vec3d m1(px[0].x - u0, px[0].y - v0, 1), m2(px[1].x - u0, px[1].y - v0, 1);
    const cv::Vec3d m3(px[3].x - u0, px[3].y - v0, 1), m4(px[2].x - u0, px[2].y - v0, 1);
    const double d2 = m2.cross(m4).dot(m3), d3 = m3.cross(m4).dot(m2);
    if (std::abs(d2) < 1e-6 || std::abs(d3) < 1e-6) return simple;
    const cv::Vec3d n2 = m2 * (m1.cross(m4).dot(m3) / d2) - m1;
    const cv::Vec3d n3 = m3 * (m1.cross(m4).dot(m2) / d3) - m1;
    const double f = 0.75 * std::max(image.width, image.height);
    const auto length = [f](const cv::Vec3d& n) { return std::sqrt((n[0] * n[0] + n[1] * n[1]) / (f * f) + n[2] * n[2]); };
    const double ratio = length(n2) / std::max(1e-9, length(n3));
    // A result far from the visible proportions means bad corners, not a surprising page.
    return (ratio > simple * 0.5 && ratio < simple * 2.0) ? ratio : simple;
}

cv::Mat load(const std::string& path) {
    cv::Mat img = cv::imread(path, cv::IMREAD_COLOR);
    if (img.empty()) throw std::runtime_error("Could not read image");
    return img;
}

// At least [side] long where the file is. The JPEG decoder shrinks several times faster than it decodes every pixel.
cv::Mat loadReduced(const std::string& path, int side) {
    for (const auto mode : {cv::IMREAD_REDUCED_COLOR_4, cv::IMREAD_REDUCED_COLOR_2}) {
        const cv::Mat img = cv::imread(path, mode);
        if (std::max(img.cols, img.rows) >= side) return img;
    }
    return load(path);
}

void save(const std::string& path, const cv::Mat& img, int quality) {
    if (!cv::imwrite(path, img, {cv::IMWRITE_JPEG_QUALITY, std::clamp(quality, 1, 100)})) {
        throw std::runtime_error("Could not write image");
    }
}

cv::Mat turned(const cv::Mat& img, int quarterTurns) {
    cv::Mat out;
    switch (((quarterTurns % 4) + 4) % 4) {
        case 1: cv::rotate(img, out, cv::ROTATE_90_CLOCKWISE); return out;
        case 2: cv::rotate(img, out, cv::ROTATE_180); return out;
        case 3: cv::rotate(img, out, cv::ROTATE_90_COUNTERCLOCKWISE); return out;
        default: return img;
    }
}

std::vector<uchar> sortedLevels(const cv::Mat& gray, const cv::Mat& mask) {
    std::vector<uchar> found;
    for (int y = 0; y < gray.rows; ++y) {
        for (int x = 0; x < gray.cols; ++x) if (mask.at<uchar>(y, x)) found.push_back(gray.at<uchar>(y, x));
    }
    std::sort(found.begin(), found.end());
    return found;
}

bool hasWriting(const cv::Mat& gray, const cv::Mat& paper, const cv::Mat& area) {
    cv::Mat limit, labels, stats, centroids;
    paper.convertTo(limit, CV_8U, 0.75);
    const cv::Mat ink = (gray < limit) & area;
    const int count = cv::connectedComponentsWithStats(ink, labels, stats, centroids, 8, CV_32S);
    int letters = 0;
    for (int i = 1; i < count; ++i) {
        const int height = stats.at<int>(i, cv::CC_STAT_HEIGHT);
        letters += height >= 3 && height <= gray.rows / 15;
    }
    return letters >= kFewestLetters;
}

// A picture printed on a page has a stronger outline than the page itself. What gives it away is the paper around it:
// even, brighter than the picture and with writing on it.
bool liesOnWrittenPaper(const cv::Mat& bgr, const Quad& quad) {
    const cv::Mat gray = toGray(bgr);
    std::vector<cv::Point> outline;
    for (const auto& p : quad) outline.emplace_back(cvRound(p.x * (bgr.cols - 1)), cvRound(p.y * (bgr.rows - 1)));
    cv::Mat inside = cv::Mat::zeros(gray.size(), CV_8U);
    cv::fillConvexPoly(inside, outline, 255);
    cv::Mat around, paper;
    cv::dilate(inside, around, square(13));
    around = ~around;
    if (cv::countNonZero(around) < static_cast<int>(gray.total()) / 20) return false;
    cv::morphologyEx(gray, paper, cv::MORPH_CLOSE, square(15));

    const auto outer = sortedLevels(paper, around), inner = sortedLevels(paper, inside);
    if (inner.empty() || outer[outer.size() / 20] < outer[outer.size() * 19 / 20] * 0.85) return false;
    if (outer[outer.size() / 2] < inner[inner.size() / 2] * 1.1) return false;
    return hasWriting(gray, paper, around);
}

bool isBand(const Quad& q) {
    const float across = dist(q[0], q[1]) + dist(q[2], q[3]), down = dist(q[1], q[2]) + dist(q[3], q[0]);
    return std::max(across, down) > kBandShape * std::min(across, down);
}

// A coloured header has a clearer outline than its page when the photo cuts the page off.
// What gives it away is even paper with writing on it along one of its long sides.
bool isHeaderOfPage(const cv::Mat& bgr, const Quad& band) {
    if (!isBand(band)) return false;
    const cv::Mat gray = toGray(bgr);
    cv::Mat paper;
    cv::morphologyEx(gray, paper, cv::MORPH_CLOSE, square(15));
    const int longSide = dist(band[0], band[1]) > dist(band[1], band[2]) ? 0 : 1;
    for (const int i : {longSide, longSide + 2}) {
        const cv::Point2f a = band[i], b = band[(i + 1) % 4], outward((b - a).y, -(b - a).x);
        std::vector<cv::Point> outline;
        for (const auto& p : {a + outward * 0.03f, b + outward * 0.03f, b + outward * 0.4f, a + outward * 0.4f}) outline.emplace_back(cvRound(p.x), cvRound(p.y));
        cv::Mat beside = cv::Mat::zeros(gray.size(), CV_8U);
        cv::fillConvexPoly(beside, outline, 255);
        const auto levels = sortedLevels(paper, beside);
        if (static_cast<double>(levels.size()) < cv::contourArea(outline) / 2) continue;
        if (levels[levels.size() / 10] < levels[levels.size() * 9 / 10] * 0.75) continue;
        if (hasWriting(gray, paper, beside)) return true;
    }
    return false;
}

}  // namespace

Detection detectPage(const cv::Mat& bgr) {
    const cv::Mat small = limitSide(bgr, kDetectSide);
    cv::Mat smooth, lab;
    cv::bilateralFilter(small, smooth, 7, 40, 7);
    cv::cvtColor(smooth, lab, cv::COLOR_BGR2Lab);
    std::vector<cv::Mat> channels;
    cv::split(lab, channels);
    cv::Mat hsv, sat;
    cv::cvtColor(smooth, hsv, cv::COLOR_BGR2HSV);
    cv::extractChannel(hsv, sat, 1);
    channels.push_back(sat);

    const cv::Mat k3 = cv::getStructuringElement(cv::MORPH_RECT, {3, 3});
    const cv::Mat k5 = cv::getStructuringElement(cv::MORPH_RECT, {5, 5});
    const cv::Mat k15 = cv::getStructuringElement(cv::MORPH_RECT, {15, 15});

    // Edges are taken from colour as well as lightness, so a white page on a pale tinted desk still separates.
    std::vector<Quad> candidates;
    for (const auto& ch : channels) {
        cv::Scalar mean, dev;
        cv::meanStdDev(ch, mean, dev);
        const double high = std::clamp(dev[0] * 1.6, 18.0, 120.0);
        cv::Mat e, closed;
        cv::Canny(ch, e, high * 0.4, high);
        cv::dilate(e, e, k3);
        cv::morphologyEx(e, closed, cv::MORPH_CLOSE, k5);
        collect(closed, candidates);
    }
    for (const auto& ch : channels) {
        cv::Mat mask;
        cv::threshold(ch, mask, 0, 255, cv::THRESH_BINARY | cv::THRESH_OTSU);
        for (int invert = 0; invert < 2; ++invert) {
            cv::Mat m = mask;
            if (invert) cv::bitwise_not(mask, m);
            cv::Mat clean;
            cv::morphologyEx(m, clean, cv::MORPH_CLOSE, k15);  // fill text
            cv::morphologyEx(clean, clean, cv::MORPH_OPEN, k15);  // cut bridges to the background
            collect(clean, candidates);
        }
    }

    // Contours need an unbroken outline. Pages cut off by the photo, held in a hand or lying in an open book have
    // none, so sides are also picked one by one from straight lines. Both kinds are judged alike, on a coarse copy.
    const cv::Mat coarse = limitSide(bgr, kDetectSide / 2);
    const EdgeField edges = outlineEdges(coarse);
    const float sx = (coarse.cols - 1) / (small.cols - 1.f), sy = (coarse.rows - 1) / (small.rows - 1.f);
    for (auto& q : candidates) {
        for (auto& p : q) p = {p.x * sx, p.y * sy};
    }
    collectFromLines(edges, candidates);

    const float w = coarse.cols - 1.f, h = coarse.rows - 1.f;
    const Quad frame = {cv::Point2f(0, 0), cv::Point2f(w, 0), cv::Point2f(w, h), cv::Point2f(0, h)};
    Quad best;
    PageScore found;
    const auto pickClearest = [&] {
        best = frame;
        found = {0, 0};
        for (const auto& q : candidates) {
            const PageScore score = scorePage(q, edges);
            if (score.value <= found.value) continue;
            found = score;
            best = q;
        }
    };
    pickClearest();
    Quad onSmall = best;
    for (auto& p : onSmall) p = {p.x / sx, p.y / sy};
    if (isHeaderOfPage(small, onSmall)) {
        candidates.erase(std::remove_if(candidates.begin(), candidates.end(), isBand), candidates.end());
        pickClearest();
    }
    if (found.edge < kLeastEdge) return {kFullFrame, 0};
    best = withHeader(withoutRim(best, candidates, edges), candidates, edges);
    for (auto& p : best) p = {std::clamp(p.x / w, 0.f, 1.f), std::clamp(p.y / h, 0.f, 1.f)};
    if (liesOnWrittenPaper(small, best)) return {kFullFrame, 0};
    return {best, std::min(found.value, 1.f)};
}

cv::Mat flatten(const cv::Mat& bgr, const Quad& quad) {
    if (quad == kFullFrame) return bgr;
    Quad px;
    for (int i = 0; i < 4; ++i) px[i] = {quad[i].x * (bgr.cols - 1), quad[i].y * (bgr.rows - 1)};

    double w = std::max(dist(px[0], px[1]), dist(px[3], px[2]));
    double h = std::max(dist(px[0], px[3]), dist(px[1], px[2]));
    const double aspect = pageAspect(px, bgr.size());
    if (w / h < aspect) w = h * aspect; else h = w / aspect;
    const double shrink = std::min(1.0, 5000.0 / std::max(w, h));
    const cv::Size size(std::max(8, cvRound(w * shrink)), std::max(8, cvRound(h * shrink)));

    const Quad target = {cv::Point2f(0, 0), cv::Point2f(size.width - 1, 0),
                         cv::Point2f(size.width - 1, size.height - 1), cv::Point2f(0, size.height - 1)};
    const cv::Mat m = cv::getPerspectiveTransform(px.data(), target.data());
    cv::Mat out;
    cv::warpPerspective(bgr, out, m, size, cv::INTER_CUBIC, cv::BORDER_REPLICATE);
    return out;
}

// The constants were fitted on real photos and drawn test pages.
cv::Mat applyFilter(const cv::Mat& bgr, Filter filter) {
    switch (filter) {
        case Filter::Magic:
            return finished(divideByBackground(bgr, estimateLight(bgr), 85), kEnhance);
        case Filter::MagicPro:
            return finished(divideByBackground(bgr, estimateLight(bgr), 85), kMagicPro);
        case Filter::NoShadow: {
            // The paper keeps a hint of warmth.
            const cv::Mat page = finished(divideByBackground(bgr, estimateLight(bgr), 85), kNoShadow);
            cv::Mat out;
            cv::multiply(page, cv::Scalar(0.968, 0.99, 1.0), out);
            return out;
        }
        case Filter::NoWatermark:
            return withoutWatermark(bgr);
        case Filter::NoHandwriting:
            return finished(withoutColouredInk(divideByBackground(bgr, estimateLight(bgr), 85)), kMagicPro);
        case Filter::Lighten: {
            std::vector<cv::Mat> ch;
            cv::split(bgr, ch);
            const cv::Mat brightest = cv::max(cv::max(ch[0], ch[1]), ch[2]);
            const int white = std::max(20, cvRound(percentile(histogram(brightest), 0.995) * 0.945));
            return levels(bgr, std::min(30, cvRound(white * 0.13)), white, 0.85);
        }
        case Filter::Grayscale:
            return toGray(bgr);
        case Filter::BlackWhite: {
            // A soft threshold tied to the local paper level. Hard shadows turn black, as in the original.
            const cv::Mat gray = toGray(bgr);
            const cv::Mat flat = divideByBackground(gray, litPaper(gray), 20);
            return levels(flat, cvRound(255 * kWhite * 0.655), cvRound(255 * kWhite * 0.985), 0.8);
        }
        case Filter::Eco: {
            // Like B&W, but large solid areas become outlines, which is where a print spends most of its ink.
            const cv::Mat gray = toGray(bgr);
            const cv::Mat flat = divideByBackground(gray, estimateBackground(gray));
            cv::Mat soft, mean, f, out;
            cv::GaussianBlur(flat, soft, {0, 0}, 0.8);
            const int block = std::max(15, std::max(gray.cols, gray.rows) / 45) | 1;
            cv::boxFilter(soft, mean, CV_32F, {block, block}, {-1, -1}, true, cv::BORDER_REPLICATE);
            soft.convertTo(f, CV_32F);
            // Where the surroundings are dark too, the threshold drops below them and the inside turns white.
            cv::Mat limit;
            cv::min(cv::Mat(mean - 40), 255 * kEcoLevel, limit);
            limit = cv::max(limit, cv::Mat((38 - mean) * 8));  // near-black areas stay solid
            const cv::Mat diff = f - limit;
            diff.convertTo(out, CV_8U, kEcoGain, 128.0);
            return out;
        }
        case Filter::Invert: {
            cv::Mat out;
            cv::bitwise_not(bgr, out);
            return out;
        }
        case Filter::Original:
            break;
    }
    return bgr;
}

cv::Mat adjustDetails(const cv::Mat& img, int details) {
    if (details == 0) return img;
    // The blur grows with the image, so that a small preview looks like the full page.
    cv::Mat soft, out;
    cv::GaussianBlur(img, soft, {}, std::max(0.6, std::max(img.cols, img.rows) / 1400.0));
    const double amount = std::clamp(details, -100, 100) / (details > 0 ? 60.0 : 100.0);
    cv::addWeighted(img, 1 + amount, soft, -amount, 0, out);
    return out;
}

cv::Mat adjustTone(const cv::Mat& img, int brightness, int contrast) {
    if (brightness == 0 && contrast == 0) return img;
    // Must stay identical to ToneAdjust.kt, which draws the live slider preview.
    const double c = 1 + std::clamp(contrast, -100, 100) / (contrast > 0 ? 100.0 : 200.0);
    const double b = std::clamp(brightness, -100, 100) * 0.9;
    cv::Mat out;
    img.convertTo(out, -1, c, 128 - 128 * c + b);
    return out;
}

Detection detectPageFrame(const unsigned char* pixels, int width, int height, int rowBytes, int quarterTurns,
                          bool blueFirst) {
    const cv::Mat frame(height, width, CV_8UC4, const_cast<unsigned char*>(pixels), rowBytes);
    cv::Mat bgr;
    cv::cvtColor(limitSide(frame, kDetectSide), bgr, blueFirst ? cv::COLOR_BGRA2BGR : cv::COLOR_RGBA2BGR);
    return detectPage(turned(bgr, quarterTurns));
}

Detection detectPageFile(const std::string& path) { return detectPage(loadReduced(path, kDetectSide * 2)); }

cv::Size renderFile(const std::string& in, const std::string& out, const Edits& edits, int maxSide, int quality) {
    cv::Mat src;
    if (maxSide > 0) {
        // Previews work on a reduced source. Twice the target leaves enough detail for a crop of half the frame.
        src = limitSide(loadReduced(in, maxSide * 2), maxSide * 2);
    } else {
        src = load(in);
    }
    cv::Mat img = limitSide(flatten(src, edits.quad), maxSide);
    img = adjustDetails(applyFilter(turned(img, edits.quarterTurns), edits.filter), edits.details);
    img = adjustTone(img, edits.brightness, edits.contrast);
    save(out, img, quality);
    return img.size();
}

void clearPaperFile(const std::string& in, const std::string& out) { save(out, estimateSmallBackground(load(in)), 95); }

cv::Mat evenlyLitGray(const std::string& path, int maxSide) {
    const cv::Mat gray = toGray(limitSide(load(path), maxSide));
    return divideByBackground(gray, estimateBackground(gray));
}

cv::Size recompressFile(const std::string& in, const std::string& out, int maxSide, int quality) {
    cv::Mat src = cv::imread(in, cv::IMREAD_ANYCOLOR);  // keeps grayscale pages single-channel
    if (src.empty()) throw std::runtime_error("Could not read image");
    const cv::Mat img = limitSide(src, maxSide);
    save(out, img, quality);
    return img.size();
}

}  // namespace scanner
