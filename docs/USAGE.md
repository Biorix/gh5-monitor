# User guide

This guide uses the English interface from the current source. The published 0.5.3 APK uses Russian labels.

## Connect

Use a data-capable USB cable and a USB Host / OTG-capable phone. Enable OTG if your phone requires it. Connect the camera, choose **PC(Tether)**, accept Android's USB permission prompt and open GH5 Monitor. Tap **Connect** if prompted.

If the camera is busy or the stream stops, give recovery a moment. Use **Menu → Connection → Reconnect GH5** if needed. If the USB session remains stuck, disconnect the cable and reconnect in PC(Tether). Avoid switching to another app while monitoring; background continuity is not guaranteed.

GH5 Monitor starts with the camera's USB preview quality. An explicit choice under **Menu → Connection → USB preview quality** is saved for the next session. If a saved quality keeps interrupting the connection, use **Reconnect with camera preview quality** on the connection screen to clear that choice.

## Main screen

The central circular control on the right in landscape, or at the bottom in portrait, is the shutter. The action follows the camera's operating mode: still capture or movie start. When recent camera telemetry confirms recording, the control changes to a red **Stop** button. It is not a phone screenshot button.

ISO, shutter, aperture, white balance and EV open scrolling setting selectors. Values come from the camera's supported choices, subject to its current mode. Unknown or unavailable camera information should not be interpreted as a real exposure value.

**PK**, **Z** and **Thirds** switch app peaking, zebra and grid independently. They can be enabled together. **AF** triggers autofocus. **MF / GH5 MF Assist** opens native camera MF Assist.

**Clean** hides the controls. Tap the display or press Android Back to restore them. The app follows screen rotation and provides separate portrait and landscape layouts.

## Native MF Assist

1. Press **MF / GH5 MF Assist**.
2. On first use, choose an area on the preview or navigator. The app remembers this phone-selected point.
3. Use navigator arrows or drag its map to move the area. Hold arrows for repeated movement.
4. Press or hold **−1× / +1×** to change camera magnification in approximately 1× steps.
5. Press MF again to exit.

This is camera-side magnification, applied before the USB preview. It is separate from the app's **1:1** pixel inspection. The map is a phone-requested position marker, not an exact measured crop box. Physical camera joystick changes and its remembered physical-button area are not synchronized back to the map. Starting video can exit the camera's MF Assist.

## Menu

| Section | Contents |
| --- | --- |
| **Tools** | Full-sized Framing, Focus and Exposure tabs. Their active tools work together. |
| **Camera** | Focus controls, status, WB, Photo Style, video / preview settings, recent originals. |
| **Display** | Brightness, viewing correction, LUT import, hold frame, save JPEG, phone MP4 proxy, photo/video comparison. |
| **Connection** | USB quality, performance / diagnostic log, reconnect and demo mode. |

### Focus and exposure tools

Set app peaking threshold under Focus and zebra threshold under Exposure. False color, histograms, waveform and vectorscope analyze the received JPEG. They do not measure RAW sensor data or reconstruct detail already clipped or compressed by the camera.

Guides, safe area, center marker and camera level are under Framing. Image rotation and anamorphic desqueeze change the preview presentation.

### LUT and viewing correction

Import a `.cube` 3D LUT under Display, then enable it and choose its strength. The parser supports cube sizes 2–64. Match the LUT to the actual incoming picture profile. Output outside 0–1 is clipped; this is an SDR viewing path.

Viewing EV, gamma and contrast change the phone preview only. They do not alter GH5 settings, saved original JPEGs, proxy source frames or exposure-tool input. A display correction is not a substitute for resolving a camera/display mismatch.

### Files and recording

- **Save original JPEG preview:** saves the received USB JPEG without LUT, guides or a new still exposure.
- **Record MP4 preview to phone:** records a silent proxy from the USB frames. It is distinct from GH5 SD-card REC / STOP.
- **Camera → Originals:** inspects recent camera file handles and lists up to 16 still images among the last 40 handles. Original JPEG transfer was hardware-verified; RW2 needs further validation. Original saving requires Android 10+.

## Compare photo and video brightness

Open **Menu → Display → Compare photo and video brightness**.

1. Enable **Unmodified USB preview**. This temporarily bypasses app LUT, viewing correction, false color, peaking and zebra without overwriting their saved settings. Camera-side processing remains present.
2. Use a stationary scene and the same fixed ISO, shutter, aperture and WB in both camera modes. Disable native magnification and held-frame display. Recording is not required.
3. Select photo mode physically on the GH5, wait two seconds, then press **Save Photo sample**.
4. Select video mode, confirm the same exposure values, wait two seconds, then press **Save Video sample**.
5. Tap **Export comparison ZIP** to save the archive to **Download/GH5 Diagnostics**.
6. Turn off the temporary neutral preview when finished to restore normal tools.

Each stage includes the next delivered live JPEG, an Android-decoded PNG and JSON with read-only camera parameters plus app settings. These buttons do not trigger the shutter or REC. Camera reads precede frame delivery; this is not a synchronized laboratory exposure measurement.

Brightness statistics use a bilinearly resized 160×120 sample including source borders. Minimum/maximum values do not establish the video signal range or full-resolution clipping. LCD brightness, Luminance Level and camera View Assist are not automatically read or changed. The cause of the reported photo/video brightness difference remains unresolved.

## Demo

Select **Menu → Connection → Demo without camera**. The app renders a local moving test scene without sending camera commands. Leave demo and reconnect when you want real USB live view.
