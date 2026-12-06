package com.parselbulucu.app;

import android.content.Context;
import android.graphics.Rect;
import android.net.Uri;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.ArrayList;
import java.util.List;

/** Görseldeki yazıyı telefonun içinde (internetsiz) okur. Ana iş parçacığında çağırmayın. */
final class Ocr {
    private Ocr() {}

    static ParselParser.Result read(Context c, Uri uri) throws Exception {
        InputImage img = InputImage.fromFilePath(c, uri);
        TextRecognizer rec = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        try {
            Text t = Tasks.await(rec.process(img));
            List<ParselParser.Line> lines = new ArrayList<>();
            for (Text.TextBlock block : t.getTextBlocks()) {
                for (Text.Line line : block.getLines()) {
                    Rect r = line.getBoundingBox();
                    if (r == null) r = new Rect(0, 0, 0, 0);
                    lines.add(new ParselParser.Line(line.getText(), r.left, r.top, r.right, r.bottom));
                }
            }
            return ParselParser.parse(lines, t.getText());
        } finally {
            rec.close();
        }
    }
}
